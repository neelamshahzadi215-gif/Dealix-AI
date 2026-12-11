package com.dealix.dealix_backend.dto;

import java.util.Collections;
import java.util.List;
import java.util.Map;

public class AIProductIdentificationResponse {

    private boolean success;
    private String message;
    private IdentifiedProductDto identifiedProduct;
    private boolean matched;
    private Long bestMatchedProductId;
    private List<MatchedProductDto> matchedProducts = Collections.emptyList();

    public AIProductIdentificationResponse() {
    }

    public AIProductIdentificationResponse(
            boolean success,
            String message,
            IdentifiedProductDto identifiedProduct,
            boolean matched,
            Long bestMatchedProductId,
            List<MatchedProductDto> matchedProducts
    ) {
        this.success = success;
        this.message = message;
        this.identifiedProduct = identifiedProduct;
        this.matched = matched;
        this.bestMatchedProductId = bestMatchedProductId;
        this.matchedProducts = matchedProducts != null ? matchedProducts : Collections.emptyList();
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public IdentifiedProductDto getIdentifiedProduct() {
        return identifiedProduct;
    }

    public void setIdentifiedProduct(IdentifiedProductDto identifiedProduct) {
        this.identifiedProduct = identifiedProduct;
    }

    public boolean isMatched() {
        return matched;
    }

    public void setMatched(boolean matched) {
        this.matched = matched;
    }

    public Long getBestMatchedProductId() {
        return bestMatchedProductId;
    }

    public void setBestMatchedProductId(Long bestMatchedProductId) {
        this.bestMatchedProductId = bestMatchedProductId;
    }

    public List<MatchedProductDto> getMatchedProducts() {
        return matchedProducts;
    }

    public void setMatchedProducts(List<MatchedProductDto> matchedProducts) {
        this.matchedProducts = matchedProducts != null ? matchedProducts : Collections.emptyList();
    }

    public static class IdentifiedProductDto {
        private String productName;
        private String brand;
        private String model;
        private String category;
        private Map<String, String> specifications = Collections.emptyMap();
        private double confidence;

        public IdentifiedProductDto() {
        }

        public IdentifiedProductDto(
                String productName,
                String brand,
                String model,
                String category,
                Map<String, String> specifications,
                double confidence
        ) {
            this.productName = productName;
            this.brand = brand;
            this.model = model;
            this.category = category;
            this.specifications = specifications != null ? specifications : Collections.emptyMap();
            this.confidence = confidence;
        }

        public String getProductName() {
            return productName;
        }

        public void setProductName(String productName) {
            this.productName = productName;
        }

        public String getBrand() {
            return brand;
        }

        public void setBrand(String brand) {
            this.brand = brand;
        }

        public String getModel() {
            return model;
        }

        public void setModel(String model) {
            this.model = model;
        }

        public String getCategory() {
            return category;
        }

        public void setCategory(String category) {
            this.category = category;
        }

        public Map<String, String> getSpecifications() {
            return specifications;
        }

        public void setSpecifications(Map<String, String> specifications) {
            this.specifications = specifications != null ? specifications : Collections.emptyMap();
        }

        public double getConfidence() {
            return confidence;
        }

        public void setConfidence(double confidence) {
            this.confidence = confidence;
        }
    }

    public static class MatchedProductDto {
        private Long productId;
        private String name;
        private String brand;
        private String model;
        private String category;
        private String barcode;
        private String imageUrl;
        private double matchScore;
        private String matchReason;

        public MatchedProductDto() {
        }

        public MatchedProductDto(
                Long productId,
                String name,
                String brand,
                String model,
                String category,
                String barcode,
                String imageUrl,
                double matchScore,
                String matchReason
        ) {
            this.productId = productId;
            this.name = name;
            this.brand = brand;
            this.model = model;
            this.category = category;
            this.barcode = barcode;
            this.imageUrl = imageUrl;
            this.matchScore = matchScore;
            this.matchReason = matchReason;
        }

        public Long getProductId() {
            return productId;
        }

        public void setProductId(Long productId) {
            this.productId = productId;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getBrand() {
            return brand;
        }

        public void setBrand(String brand) {
            this.brand = brand;
        }

        public String getModel() {
            return model;
        }

        public void setModel(String model) {
            this.model = model;
        }

        public String getCategory() {
            return category;
        }

        public void setCategory(String category) {
            this.category = category;
        }

        public String getBarcode() {
            return barcode;
        }

        public void setBarcode(String barcode) {
            this.barcode = barcode;
        }

        public String getImageUrl() {
            return imageUrl;
        }

        public void setImageUrl(String imageUrl) {
            this.imageUrl = imageUrl;
        }

        public double getMatchScore() {
            return matchScore;
        }

        public void setMatchScore(double matchScore) {
            this.matchScore = matchScore;
        }

        public String getMatchReason() {
            return matchReason;
        }

        public void setMatchReason(String matchReason) {
            this.matchReason = matchReason;
        }
    }
}