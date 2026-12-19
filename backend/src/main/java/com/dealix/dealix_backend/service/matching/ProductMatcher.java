
package com.dealix.dealix_backend.service.matching;

import com.dealix.dealix_backend.entity.Product;
import com.dealix.dealix_backend.service.scraping.RawOffer;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class ProductMatcher {

    private final TitleNormalizer titleNormalizer;

    private static final Set<String> ACCESSORY_KEYWORDS = Set.of(
            "cover", "case", "charger", "cable",
            "protector", "earphone", "headphone",
            "tempered", "glass", "skin"
    );

    private static final Set<String> VARIANT_STOP_WORDS = Set.of(
            "gb", "tb", "mb", "ram", "rom",
            "black", "white", "blue", "green",
            "silver", "gold", "purple", "titanium",
            "gray", "grey", "pink", "red",
            "storage", "memory", "5g", "4g"
    );

    private static final Set<String> MODEL_DESCRIPTORS = Set.of(
            "ultra", "pro", "max", "plus", "mini",
            "fold", "flip", "fe", "edge",
            "note", "air", "lite", "neo", "se"
    );

    public ProductMatcher(TitleNormalizer titleNormalizer) {
        this.titleNormalizer = titleNormalizer;
    }

    public double calculateSimilarity(Product product, RawOffer offer) {

        if (product == null || offer == null
                || product.getName() == null
                || offer.listingTitle() == null) {
            return 0.0;
        }

        String productName =
                titleNormalizer.normalize(product.getName());

        String listingTitle =
                titleNormalizer.normalize(offer.listingTitle());

        if (productName.isBlank() || listingTitle.isBlank()) {
            return 0.0;
        }

        Set<String> productTokens = tokenize(productName);
        Set<String> listingTokens = tokenize(listingTitle);

        if (productTokens.isEmpty() || listingTokens.isEmpty()) {
            return 0.0;
        }

        if (isAccessory(listingTokens)) {
            return 0.0;
        }

        // Brand must match completely.
        if (product.getBrand() != null
                && !product.getBrand().isBlank()) {

            Set<String> brandTokens = tokenize(
                    titleNormalizer.normalize(product.getBrand())
            );

            if (!listingTokens.containsAll(brandTokens)) {
                return 0.0;
            }
        }

        // Determine expected and actual model identities.
        String expectedModel =
                product.getModel() != null && !product.getModel().isBlank()
                        ? product.getModel()
                        : productName;

        Set<String> expectedIdentity =
                extractModelIdentity(expectedModel);

        Set<String> actualIdentity =
                extractModelIdentity(listingTitle);

        // Exact model identity is required.
        if (!expectedIdentity.isEmpty()
                && !expectedIdentity.equals(actualIdentity)) {
            return 0.0;
        }

        // Measure product-token coverage instead of penalizing
        // additional listing words such as PTA and SIM details.
        Set<String> common = new HashSet<>(productTokens);
        common.retainAll(listingTokens);

        double score = (double) common.size() / productTokens.size();

        if (product.getBrand() != null
                && !product.getBrand().isBlank()) {
            score += 0.15;
        }

        if (!expectedIdentity.isEmpty()) {
            score += 0.15;
        }

        return Math.min(score, 1.0);
    }

    public boolean isMatch(Product product, RawOffer offer) {
        return calculateSimilarity(product, offer) >= 0.60;
    }

    private Set<String> extractModelIdentity(String value) {

        List<String> tokens = Arrays.asList(
                titleNormalizer.normalize(value).split("\\s+")
        );

        int modelStart = -1;

        for (int i = 0; i < tokens.size(); i++) {
            if (containsDigit(tokens.get(i))) {
                modelStart = i;
                break;
            }
        }

        if (modelStart == -1) {
            return Set.of();
        }

        Set<String> identity = new HashSet<>();

        // Capture model descriptor before model number, if present.
        if (modelStart > 0) {
            String previous = tokens.get(modelStart - 1);

            if (MODEL_DESCRIPTORS.contains(previous)) {
                identity.add(previous);
            }
        }

        // Capture model number and descriptors immediately after it.
        for (int i = modelStart; i < tokens.size(); i++) {

            String token = tokens.get(i);

            // Ignore storage, RAM, color and network information.
            if (VARIANT_STOP_WORDS.contains(token)
                    || isStorageOrRam(token)) {
                break;
            }

            if (containsDigit(token)) {
                identity.add(token);
                continue;
            }

            if (MODEL_DESCRIPTORS.contains(token)) {
                identity.add(token);
                continue;
            }

            // Stop when ordinary descriptive text starts.
            break;
        }

        return identity;
    }

    private boolean isStorageOrRam(String token) {
        return token.matches("\\d+(gb|tb|mb)")
                || token.matches("\\d+gb");
    }

    private boolean containsDigit(String value) {
        return value.chars().anyMatch(Character::isDigit);
    }

    private Set<String> tokenize(String value) {
        return Arrays.stream(value.split("\\s+"))
                .filter(token -> !token.isBlank())
                .collect(Collectors.toSet());
    }

    private boolean isAccessory(Set<String> tokens) {
        return tokens.stream().anyMatch(ACCESSORY_KEYWORDS::contains);
    }
}
