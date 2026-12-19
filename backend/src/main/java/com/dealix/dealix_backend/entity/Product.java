
package com.dealix.dealix_backend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "category_id")
    private Long categoryId;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(length = 150)
    private String brand;

    @Column(length = 150)
    private String model;

    @Column(length = 64)
    private String barcode;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "image_url", length = 2048)
    private String imageUrl;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    public Product() {
    }

    public Long getId() {
        return id;
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public String getName() {
        return name;
    }

    public String getBrand() {
        return brand;
    }

    public String getModel() {
        return model;
    }

    public String getBarcode() {
        return barcode;
    }

    public String getDescription() {
        return description;
    }

    public String getImageUrl() {
        return imageUrl;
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
    public Product(
        Long categoryId,
        String name,
        String brand,
        String model,
        String barcode,
        String description,
        String imageUrl,
        String status
) {
    this.categoryId = categoryId;
    this.name = name;
    this.brand = brand;
    this.model = model;
    this.barcode = barcode;
    this.description = description;
    this.imageUrl = imageUrl;
    this.status = status;
}
public void updateDetails(
        Long categoryId,
        String name,
        String brand,
        String model,
        String barcode,
        String description,
        String imageUrl
) {
    this.categoryId = categoryId;
    this.name = name;
    this.brand = brand;
    this.model = model;
    this.barcode = barcode;
    this.description = description;
    this.imageUrl = imageUrl;
}
public void deactivate() {
    this.status = "INACTIVE";
}
}

