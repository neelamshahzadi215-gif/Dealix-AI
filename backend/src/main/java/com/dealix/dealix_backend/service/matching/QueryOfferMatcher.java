package com.dealix.dealix_backend.service.matching;

import com.dealix.dealix_backend.service.scraping.RawOffer;
import com.dealix.dealix_backend.service.scraping.SearchQuery;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Component
public class QueryOfferMatcher {

    private final TitleNormalizer titleNormalizer;

    private static final Set<String> ACCESSORY_KEYWORDS = Set.of(
            "cover", "case", "charger", "cable", "protector",
            "earphone", "headphone", "tempered", "glass", "skin"
    );

    private static final Set<String> MODEL_DESCRIPTORS = Set.of(
            "ultra", "pro", "max", "plus", "mini", "fold",
            "flip", "fe", "edge", "note", "air", "lite",
            "neo", "se", "xl"
    );

    private static final Set<String> IGNORED_WORDS = Set.of(
            "buy", "price", "online", "new", "latest",
            "official", "original", "with", "for", "the"
    );

    private static final Pattern CAPACITY_PATTERN =
            Pattern.compile("\\b\\d+(?:gb|tb)\\b");

    private static final Pattern RAM_PATTERN =
            Pattern.compile(
                    "(\\d+(?:gb|tb))\\s*ram|ram\\s*(\\d+(?:gb|tb))"
            );

    private static final Pattern STORAGE_PATTERN =
            Pattern.compile(
                    "(\\d+(?:gb|tb))\\s*storage|storage\\s*(\\d+(?:gb|tb))"
            );

    public QueryOfferMatcher(TitleNormalizer titleNormalizer) {
        this.titleNormalizer = titleNormalizer;
    }

    public boolean isMatch(SearchQuery query, RawOffer offer) {

        if (query == null || offer == null
                || offer.listingTitle() == null
                || offer.listingTitle().isBlank()) {
            return false;
        }

        String queryText = String.join(" ",
                safe(query.brand()),
                safe(query.model()),
                query.specs() == null ? "" : String.join(" ", query.specs()),
                safe(query.freeText())
        );

        String normalizedQuery = titleNormalizer.normalize(queryText);

        if (normalizedQuery.isBlank()) {
            return false;
        }

        Set<String> queryTokens = tokens(normalizedQuery);

        if (queryTokens.isEmpty()) {
            return false;
        }

        String normalizedTitle =
                titleNormalizer.normalize(offer.listingTitle());

        Map<String, String> specifications = offer.specifications();

        String specificationText = specifications == null
                ? ""
                : String.join(" ", specifications.values());

        String normalizedListing = titleNormalizer.normalize(
                normalizedTitle + " " + specificationText
        );

        Set<String> titleTokens = tokens(normalizedListing);

        boolean queryContainsAccessory = queryTokens.stream()
                .anyMatch(ACCESSORY_KEYWORDS::contains);

        if (!queryContainsAccessory
                && titleTokens.stream().anyMatch(ACCESSORY_KEYWORDS::contains)) {
            return false;
        }

        Set<String> queryDescriptors = queryTokens.stream()
                .filter(MODEL_DESCRIPTORS::contains)
                .collect(Collectors.toSet());

        Set<String> titleDescriptors = titleTokens.stream()
                .filter(MODEL_DESCRIPTORS::contains)
                .collect(Collectors.toSet());

        if (!queryDescriptors.equals(titleDescriptors)) {
            return false;
        }

        if (!matchesRequestedCapacities(
                normalizedQuery,
                normalizedTitle,
                specifications
        )) {
            return false;
        }

        long matchedTokens = queryTokens.stream()
                .filter(titleTokens::contains)
                .count();

        double matchScore = (double) matchedTokens / queryTokens.size();

        return matchScore >= 0.60;
    }

    private boolean matchesRequestedCapacities(
            String normalizedQuery,
            String normalizedTitle,
            Map<String, String> specifications
    ) {

        Set<String> requestedRam =
                extractContextualCapacities(normalizedQuery, RAM_PATTERN);

        Set<String> requestedStorage =
                extractContextualCapacities(normalizedQuery, STORAGE_PATTERN);

        Set<String> allQueryCapacities =
                extractAllCapacities(normalizedQuery);

        Set<String> explicitlyClassified = new HashSet<>();
        explicitlyClassified.addAll(requestedRam);
        explicitlyClassified.addAll(requestedStorage);

        Set<String> genericCapacities =
                new HashSet<>(allQueryCapacities);

        genericCapacities.removeAll(explicitlyClassified);

        // Unlabelled capacity in a product query is treated as storage.
        requestedStorage.addAll(genericCapacities);

        if (!requestedRam.isEmpty()
                && !matchesCapacity(
                        requestedRam,
                        "ram",
                        normalizedTitle,
                        specifications
                )) {
            return false;
        }

        if (!requestedStorage.isEmpty()
                && !matchesCapacity(
                        requestedStorage,
                        "storage",
                        normalizedTitle,
                        specifications
                )) {
            return false;
        }

        return true;
    }

    private boolean matchesCapacity(
            Set<String> requested,
            String specificationKey,
            String normalizedTitle,
            Map<String, String> specifications
    ) {

        String specificationValue = specifications == null
                ? null
                : specifications.get(specificationKey);

        Set<String> actualCapacities;

        if (specificationValue != null
                && !specificationValue.isBlank()) {

            // Structured specification takes priority over the title.
            actualCapacities = extractAllCapacities(
                    titleNormalizer.normalize(specificationValue)
            );

        } else {

            // Fall back to explicitly labelled capacities in the title.
            Pattern contextPattern = specificationKey.equals("ram")
                    ? RAM_PATTERN
                    : STORAGE_PATTERN;

            actualCapacities = extractContextualCapacities(
                    normalizedTitle,
                    contextPattern
            );

            if (specificationKey.equals("storage")) {

                Set<String> genericTitleCapacities =
                        extractAllCapacities(normalizedTitle);

                Set<String> explicitlyClassified =
                        new HashSet<>();

                explicitlyClassified.addAll(
                        extractContextualCapacities(
                                normalizedTitle,
                                RAM_PATTERN
                        )
                );

                explicitlyClassified.addAll(
                        extractContextualCapacities(
                                normalizedTitle,
                                STORAGE_PATTERN
                        )
                );

                genericTitleCapacities.removeAll(explicitlyClassified);
                actualCapacities.addAll(genericTitleCapacities);
            }
        }

        return actualCapacities.containsAll(requested);
    }

    private Set<String> extractContextualCapacities(
            String text,
            Pattern pattern
    ) {

        Set<String> capacities = new HashSet<>();
        Matcher matcher = pattern.matcher(text);

        while (matcher.find()) {

            String capacity = matcher.group(1) != null
                    ? matcher.group(1)
                    : matcher.group(2);

            if (capacity != null) {
                capacities.add(capacity);
            }
        }

        return capacities;
    }

    private Set<String> extractAllCapacities(String text) {

        Set<String> capacities = new HashSet<>();
        Matcher matcher = CAPACITY_PATTERN.matcher(text);

        while (matcher.find()) {
            capacities.add(matcher.group());
        }

        return capacities;
    }

    private Set<String> tokens(String value) {

        return Arrays.stream(value.split("\\s+"))
                .filter(token -> !token.isBlank())
                .filter(token -> !IGNORED_WORDS.contains(token))
                .collect(Collectors.toSet());
    }

    private String safe(String value) {
        return value == null ? "" : value.trim();
    }
}