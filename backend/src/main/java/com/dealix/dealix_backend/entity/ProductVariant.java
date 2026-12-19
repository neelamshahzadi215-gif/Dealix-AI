package com.dealix.dealix_backend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "product_variants",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_product_variant_key",
            columnNames = {"product_id", "variant_key"}
        )
    }
)
public class ProductVariant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "variant_key", nullable = false, length = 191)
    private String variantKey;

    @Column(name = "storage_gb")
    private Integer storageGb;

    @Column(name = "ram_gb")
    private Integer ramGb;

    @Column(length = 100)
    private String color;

    @Column(nullable = false, length = 20)
    private String status = "ACTIVE";

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    public ProductVariant() {
    }

    public ProductVariant(
            Long productId,
            String variantKey,
            Integer storageGb,
            Integer ramGb,
            String color
    ) {
        this.productId = productId;
        this.variantKey = variantKey;
        this.storageGb = storageGb;
        this.ramGb = ramGb;
        this.color = color;
        this.status = "ACTIVE";
    }

    public Long getId() {
        return id;
    }

    public Long getProductId() {
        return productId;
    }

    public String getVariantKey() {
        return variantKey;
    }

    public Integer getStorageGb() {
        return storageGb;
    }

    public Integer getRamGb() {
        return ramGb;
    }

    public String getColor() {
        return color;
    }

    public String getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void updateDetails(
            String variantKey,
            Integer storageGb,
            Integer ramGb,
            String color
    ) {
        this.variantKey = variantKey;
        this.storageGb = storageGb;
        this.ramGb = ramGb;
        this.color = color;
    }

    public void deactivate() {
        this.status = "INACTIVE";
    }
}
