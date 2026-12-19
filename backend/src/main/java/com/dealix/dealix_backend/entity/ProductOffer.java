
package com.dealix.dealix_backend.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "product_offers")
public class ProductOffer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "variant_id")
    private Long variantId;

    @Column(name = "store_id", nullable = false)
    private Long storeId;

    @Column(name = "external_listing_id", length = 191)
    private String externalListingId;

    @Column(name = "listing_title", nullable = false, length = 500)
    private String listingTitle;

    @Column(name = "seller_name", length = 200)
    private String sellerName;

    @Column(name = "listing_url", nullable = false, length = 2048)
    private String listingUrl;

    @Column(name = "normalized_url_hash", columnDefinition = "BINARY(32)")
    private byte[] normalizedUrlHash;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(name = "shipping_cost", nullable = false, precision = 12, scale = 2)
    private BigDecimal shippingCost;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false, length = 30)
    private String availability;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "first_seen_at", insertable = false, updatable = false)
    private LocalDateTime firstSeenAt;

    @Column(name = "last_seen_at")
    private LocalDateTime lastSeenAt;

    @Column(name = "last_checked_at")
    private LocalDateTime lastCheckedAt;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    public ProductOffer() {
    }

    public ProductOffer(
            Long productId,
            Long storeId,
            String externalListingId,
            String listingTitle,
            String sellerName,
            String listingUrl,
            BigDecimal price,
            BigDecimal shippingCost,
            String currency,
            String availability
    ) {
        this.productId = productId;
        this.storeId = storeId;
        this.externalListingId = externalListingId;
        this.listingTitle = listingTitle;
        this.sellerName = sellerName;
        this.listingUrl = listingUrl;
        this.price = price;
        this.shippingCost = shippingCost;
        this.currency = currency;
        this.availability = availability;
        this.status = "ACTIVE";
    }

    public Long getId() {
        return id;
    }

    public Long getProductId() {
        return productId;
    }

    public Long getVariantId() {
        return variantId;
    }

    public void setVariantId(Long variantId) {
        this.variantId = variantId;
    }

    public Long getStoreId() {
        return storeId;
    }

    public String getExternalListingId() {
        return externalListingId;
    }

    public String getListingTitle() {
        return listingTitle;
    }

    public String getSellerName() {
        return sellerName;
    }

    public String getListingUrl() {
        return listingUrl;
    }

    public byte[] getNormalizedUrlHash() {
        return normalizedUrlHash;
    }

    public void setNormalizedUrlHash(byte[] normalizedUrlHash) {
        this.normalizedUrlHash = normalizedUrlHash;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public BigDecimal getShippingCost() {
        return shippingCost;
    }

    public String getCurrency() {
        return currency;
    }

    public String getAvailability() {
        return availability;
    }

    public String getStatus() {
        return status;
    }

    public LocalDateTime getFirstSeenAt() {
        return firstSeenAt;
    }

    public LocalDateTime getLastSeenAt() {
        return lastSeenAt;
    }

    public LocalDateTime getLastCheckedAt() {
        return lastCheckedAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void updateDetails(
            String listingTitle,
            String sellerName,
            String listingUrl,
            BigDecimal price,
            BigDecimal shippingCost,
            String currency,
            String availability
    ) {
        this.listingTitle = listingTitle;
        this.sellerName = sellerName;
        this.listingUrl = listingUrl;
        this.price = price;
        this.shippingCost = shippingCost;
        this.currency = currency;
        this.availability = availability;
    }

    public void updateFromScraper(
            String externalListingId,
            String listingTitle,
            String sellerName,
            String listingUrl,
            BigDecimal price,
            BigDecimal shippingCost,
            String currency,
            String availability
    ) {
        updateDetails(
                listingTitle,
                sellerName,
                listingUrl,
                price,
                shippingCost,
                currency,
                availability
        );

        this.externalListingId = externalListingId;
        this.status = "ACTIVE";
        markAsSeen();
    }

    public void markAsSeen() {
        LocalDateTime now = LocalDateTime.now();
        this.lastSeenAt = now;
        this.lastCheckedAt = now;
    }

    public void deactivate() {
        this.status = "INACTIVE";
    }
}
