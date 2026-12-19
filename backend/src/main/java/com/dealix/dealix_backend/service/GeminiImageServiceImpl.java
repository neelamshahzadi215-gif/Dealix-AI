package com.dealix.dealix_backend.service;

import com.dealix.dealix_backend.config.GeminiConfig;
import com.dealix.dealix_backend.dto.AIProductIdentificationResponse;
import com.dealix.dealix_backend.dto.AIProductIdentificationResponse.IdentifiedProductDto;
import com.dealix.dealix_backend.dto.AIProductIdentificationResponse.MatchedProductDto;
import com.dealix.dealix_backend.entity.Product;
import com.dealix.dealix_backend.exception.ImageScanException;
import com.dealix.dealix_backend.repository.ProductRepository;
import com.dealix.dealix_backend.validator.ImageValidator;
import com.dealix.dealix_backend.validator.ImageValidator.ValidatedImage;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

@Service
public class GeminiImageServiceImpl implements GeminiImageService {

    private static final Logger log = LoggerFactory.getLogger(GeminiImageServiceImpl.class);

    private static final String EXTRACTION_PROMPT = """
            You are a product identification assistant for a shopping price-comparison app.
            Analyze the attached product image and extract structured retail product details.
            Respond ONLY with valid raw JSON (no markdown code fences, no extra commentary) using this exact schema:
            {
              "productName": "full concise product title or null if unrecognizable",
              "brand": "manufacturer or brand name or null",
              "model": "specific model number or variant or null",
              "category": "general shopping category (e.g., Smartphones, Laptops, Headphones, Appliances) or null",
              "specifications": {
                "key": "value"
              },
              "confidence": 0.0
            }
            Rules:
            - Do not invent brand or model names if they are not visible or strongly identifiable.
            - Keep specifications concise (e.g., storage, color, RAM, capacity, size).
            - Set confidence between 0.0 and 1.0.
            """;

    private final ImageValidator imageValidator;
    private final GeminiConfig geminiConfig;
    private final RestClient geminiRestClient;
    private final ProductRepository productRepository;
    private final ObjectMapper objectMapper;

    // Server-side daily CostGuard counter per Backend Design PDF Section 13
    private final AtomicReference<LocalDate> currentBudgetDay = new AtomicReference<>(LocalDate.now());
    private final AtomicInteger dailyCallsUsed = new AtomicInteger(0);

    public GeminiImageServiceImpl(
            ImageValidator imageValidator,
            GeminiConfig geminiConfig,
            @Qualifier("geminiRestClient") RestClient geminiRestClient,
            ProductRepository productRepository,
            ObjectMapper objectMapper
    ) {
        this.imageValidator = imageValidator;
        this.geminiConfig = geminiConfig;
        this.geminiRestClient = geminiRestClient;
        this.productRepository = productRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public AIProductIdentificationResponse identifyAndMatchProduct(
            MultipartFile image,
            String barcodeHint,
            String ocrHint
    ) {
        // 1. Validate image size (<= 3 MB) and JPEG/PNG signature
        ValidatedImage validatedImage = imageValidator.validate(image);

        // 2. Cheapest source first: check active DB by barcode if provided before calling Gemini
        if (barcodeHint != null && !barcodeHint.isBlank()) {
            Optional<Product> barcodeMatch = productRepository.findActiveByBarcode(barcodeHint.trim());
            if (barcodeMatch.isPresent()) {
                Product product = barcodeMatch.get();
                IdentifiedProductDto identified = new IdentifiedProductDto(
                        product.getName(),
                        product.getBrand(),
                        product.getModel(),
                        product.getCategory() != null ? product.getCategory().getName() : null,
                        Collections.emptyMap(),
                        1.0
                );
                MatchedProductDto matchedDto = toMatchedDto(product, 1.0, "Exact active barcode match");
                return new AIProductIdentificationResponse(
                        true,
                        "Product matched via barcode.",
                        identified,
                        true,
                        product.getId(),
                        List.of(matchedDto)
                );
            }
        }

        // 3. Enforce Gemini configuration & daily cost cap
        if (!geminiConfig.isConfigured()) {
            throw new ImageScanException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "AI_NOT_CONFIGURED",
                    "Live image identification is currently unavailable, please enter the product details.",
                    null
            );
        }
        reserveDailyGeminiQuota();

        // 4. Call Gemini Vision API
        IdentifiedProductDto identified = callGeminiForProduct(validatedImage, ocrHint);

        if (isBlank(identified.getProductName()) && isBlank(identified.getBrand()) && isBlank(identified.getModel())) {
            return new AIProductIdentificationResponse(
                    true,
                    "Could not clearly identify a product from the image. Please try a clearer photo or enter details manually.",
                    identified,
                    false,
                    null,
                    Collections.emptyList()
            );
        }

        // 5. Match against existing ACTIVE products in MySQL (do not invent product IDs)
        List<MatchedProductDto> matches = matchActiveProductsInDatabase(identified);

        if (matches.isEmpty()) {
            return new AIProductIdentificationResponse(
                    true,
                    "Product identified, but no matching active product was found in our catalog.",
                    identified,
                    false,
                    null,
                    Collections.emptyList()
            );
        }

        Long bestProductId = matches.get(0).getProductId();
        return new AIProductIdentificationResponse(
                true,
                "Product identified and matched against active catalog.",
                identified,
                true,
                bestProductId,
                matches
        );
    }

    private void reserveDailyGeminiQuota() {
        LocalDate today = LocalDate.now();
        LocalDate trackedDay = currentBudgetDay.get();
        if (!today.equals(trackedDay) && currentBudgetDay.compareAndSet(trackedDay, today)) {
            dailyCallsUsed.set(0);
        }

        int used = dailyCallsUsed.incrementAndGet();
        if (used > geminiConfig.getDailyCap()) {
            dailyCallsUsed.decrementAndGet();
            throw new ImageScanException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "AI_QUOTA_EXCEEDED",
                    "Live image identification is busy, please enter the product details.",
                    Map.of("dailyCap", geminiConfig.getDailyCap())
            );
        }
    }

    private IdentifiedProductDto callGeminiForProduct(ValidatedImage image, String ocrHint) {
        String prompt = EXTRACTION_PROMPT;
        if (ocrHint != null && !ocrHint.isBlank()) {
            String sanitizedOcr = ocrHint.trim().substring(0, Math.min(ocrHint.trim().length(), 300));
            prompt = prompt + "\nOptional on-device OCR text hint: " + sanitizedOcr;
        }

        String base64Image = Base64.getEncoder().encodeToString(image.bytes());

        Map<String, Object> requestBody = Map.of(
                "contents", List.of(
                        Map.of(
                                "parts", List.of(
                                        Map.of("text", prompt),
                                        Map.of(
                                                "inline_data", Map.of(
                                                        "mime_type", image.mimeType(),
                                                        "data", base64Image
                                                )
                                        )
                                )
                        )
                ),
                "generationConfig", Map.of(
                        "temperature", 0.1,
                        "responseMimeType", "application/json"
                )
        );

        GeminiGenerateResponse rawResponse;
        try {
            rawResponse = geminiRestClient.post()
                    .uri("/models/{model}:generateContent", geminiConfig.getModel())
                    .header("x-goog-api-key", geminiConfig.getKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(requestBody)
                    .retrieve()
                    .body(GeminiGenerateResponse.class);
        } catch (RestClientException ex) {
            log.warn("Gemini image identification request failed due to upstream client/network error.");
            throw new ImageScanException(
                    HttpStatus.BAD_GATEWAY,
                    "AI_SERVICE_UNAVAILABLE",
                    "Live image identification is busy, please enter the product details.",
                    null
            );
        }

        String jsonText = extractCandidateText(rawResponse);
        return parseGeminiProductJson(jsonText);
    }

    private String extractCandidateText(GeminiGenerateResponse response) {
        if (response == null || response.candidates() == null || response.candidates().isEmpty()) {
            throw new ImageScanException(
                    HttpStatus.BAD_GATEWAY,
                    "AI_EMPTY_RESPONSE",
                    "AI service returned an empty response. Please try again or enter product details.",
                    null
            );
        }

        GeminiCandidate firstCandidate = response.candidates().get(0);
        if (firstCandidate.content() == null || firstCandidate.content().parts() == null) {
            throw new ImageScanException(
                    HttpStatus.BAD_GATEWAY,
                    "AI_UNEXPECTED_RESPONSE",
                    "AI service returned an unexpected response structure.",
                    null
            );
        }

        return firstCandidate.content().parts().stream()
                .map(GeminiPart::text)
                .filter(Objects::nonNull)
                .findFirst()
                .orElseThrow(() -> new ImageScanException(
                        HttpStatus.BAD_GATEWAY,
                        "AI_UNEXPECTED_RESPONSE",
                        "AI response did not contain product text.",
                        null
                ));
    }

    private IdentifiedProductDto parseGeminiProductJson(String rawText) {
        String cleaned = rawText.trim();
        if (cleaned.startsWith("```")) {
            cleaned = cleaned.replaceAll("^```(?:json)?\\s*", "").replaceAll("\\s*```$", "").trim();
        }

        try {
            GeminiExtractedPayload payload = objectMapper.readValue(cleaned, GeminiExtractedPayload.class);
            double boundedConfidence = Math.max(0.0, Math.min(1.0, payload.confidence() != null ? payload.confidence() : 0.0));
            return new IdentifiedProductDto(
                    cleanNullable(payload.productName()),
                    cleanNullable(payload.brand()),
                    cleanNullable(payload.model()),
                    cleanNullable(payload.category()),
                    payload.specifications() != null ? payload.specifications() : Collections.emptyMap(),
                    boundedConfidence
            );
        } catch (Exception ex) {
            log.warn("Failed to parse structured JSON from Gemini response.");
            throw new ImageScanException(
                    HttpStatus.BAD_GATEWAY,
                    "AI_PARSE_ERROR",
                    "Unable to parse AI product identification output.",
                    null
            );
        }
    }

    private List<MatchedProductDto> matchActiveProductsInDatabase(IdentifiedProductDto identified) {
        Map<Long, Product> candidateMap = new LinkedHashMap<>();

        if (!isBlank(identified.getBrand()) && !isBlank(identified.getModel())) {
            productRepository.findActiveByExactBrandAndModel(identified.getBrand(), identified.getModel())
                    .forEach(p -> candidateMap.put(p.getId(), p));
        }

        productRepository.findActiveCandidates(
                        identified.getBrand(),
                        identified.getModel(),
                        identified.getProductName()
                )
                .forEach(p -> candidateMap.putIfAbsent(p.getId(), p));

        if (candidateMap.isEmpty()) {
            return Collections.emptyList();
        }

        List<ScoredMatch> scoredMatches = new ArrayList<>();
        for (Product product : candidateMap.values()) {
            double score = computeMatchScore(identified, product);
            if (score >= 0.55) {
                String reason = buildMatchReason(identified, product, score);
                scoredMatches.add(new ScoredMatch(toMatchedDto(product, score, reason), score));
            }
        }

        scoredMatches.sort(Comparator.comparingDouble(ScoredMatch::score).reversed());
        return scoredMatches.stream()
                .limit(5)
                .map(ScoredMatch::dto)
                .toList();
    }

    private double computeMatchScore(IdentifiedProductDto identified, Product dbProduct) {
        double score = 0.0;

        String idBrand = normalize(identified.getBrand());
        String dbBrand = normalize(dbProduct.getBrand());
        boolean brandMatched = false;
        if (!idBrand.isEmpty() && !dbBrand.isEmpty()) {
            if (idBrand.equals(dbBrand)) {
                score += 0.35;
                brandMatched = true;
            } else if (dbBrand.contains(idBrand) || idBrand.contains(dbBrand)) {
                score += 0.25;
                brandMatched = true;
            }
        }

        String idModel = normalize(identified.getModel());
        String dbModel = normalize(dbProduct.getModel());
        String dbName = normalize(dbProduct.getName());
        boolean modelMatched = false;
        if (!idModel.isEmpty()) {
            if (!dbModel.isEmpty() && idModel.equals(dbModel)) {
                score += 0.45;
                modelMatched = true;
            } else if ((!dbModel.isEmpty() && (dbModel.contains(idModel) || idModel.contains(dbModel)))
                    || dbName.contains(idModel)) {
                score += 0.35;
                modelMatched = true;
            }
        }

        // Token overlap across product name & specifications (Jaccard-inspired)
        Set<String> queryTokens = tokenize(
                joinNonBlank(identified.getBrand(), identified.getModel(), identified.getProductName())
        );
        Set<String> dbTokens = tokenize(
                joinNonBlank(dbProduct.getBrand(), dbProduct.getModel(), dbProduct.getName())
        );

        if (!queryTokens.isEmpty() && !dbTokens.isEmpty()) {
            long intersection = queryTokens.stream().filter(dbTokens::contains).count();
            long union = queryTokens.size() + dbTokens.size() - intersection;
            double jaccard = union > 0 ? (double) intersection / union : 0.0;
            score += jaccard * 0.20;
        }

        // Prevent false positives if neither brand nor model aligns
        if (!brandMatched && !modelMatched && score < 0.70) {
            return 0.0;
        }

        return Math.round(Math.min(1.0, score) * 100.0) / 100.0;
    }

    private String buildMatchReason(IdentifiedProductDto identified, Product product, double score) {
        if (score >= 0.85) {
            return "Strong brand and model match in active catalog";
        }
        if (!isBlank(identified.getBrand()) && !isBlank(product.getBrand())
                && normalize(identified.getBrand()).equals(normalize(product.getBrand()))) {
            return "Brand and product specification similarity match";
        }
        return "Partial title and model token match";
    }

    private MatchedProductDto toMatchedDto(Product product, double score, String reason) {
        return new MatchedProductDto(
                product.getId(),
                product.getName(),
                product.getBrand(),
                product.getModel(),
                product.getCategory() != null ? product.getCategory().getName() : null,
                product.getBarcode(),
                product.getImageUrl(),
                score,
                reason
        );
    }

    private String normalize(String value) {
        if (value == null) {
            return "";
        }
        return value.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private Set<String> tokenize(String text) {
        String normalized = normalize(text);
        if (normalized.isEmpty()) {
            return Collections.emptySet();
        }
        return Arrays.stream(normalized.split(" "))
                .filter(token -> token.length() > 1)
                .collect(Collectors.toSet());
    }

    private String joinNonBlank(String... parts) {
        return Arrays.stream(parts)
                .filter(p -> p != null && !p.isBlank())
                .collect(Collectors.joining(" "));
    }

    private String cleanNullable(String val) {
        if (val == null || val.isBlank() || "null".equalsIgnoreCase(val.trim())) {
            return null;
        }
        return val.trim();
    }

    private boolean isBlank(String val) {
        return val == null || val.isBlank();
    }

    private record ScoredMatch(MatchedProductDto dto, double score) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record GeminiGenerateResponse(List<GeminiCandidate> candidates) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record GeminiCandidate(GeminiContent content) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record GeminiContent(List<GeminiPart> parts) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record GeminiPart(String text) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record GeminiExtractedPayload(
            String productName,
            String brand,
            String model,
            String category,
            Map<String, String> specifications,
            Double confidence
    ) {
    }
}