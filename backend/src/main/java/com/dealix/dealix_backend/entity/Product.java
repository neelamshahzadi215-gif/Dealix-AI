
package com.dealix.dealix_backend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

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
    private String status = "ACTIVE";

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    public Product() {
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
        setCategoryId(categoryId);
        this.name = name;
        this.brand = brand;
        this.model = model;
        this.barcode = barcode;
        this.description = description;
        this.imageUrl = imageUrl;
        this.status = status;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Category getCategory() {
        return category;
    }

    public void setCategory(Category category) {
        this.category = category;
    }

    public Long getCategoryId() {
        return category != null ? category.getId() : null;
    }

    public void setCategoryId(Long categoryId) {
        if (categoryId == null) {
            this.category = null;
        } else {
            Category newCategory = new Category();
            newCategory.setId(categoryId);
            this.category = newCategory;
        }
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

    public String getBarcode() {
        return barcode;
    }

    public void setBarcode(String barcode) {
        this.barcode = barcode;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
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
        setCategoryId(categoryId);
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
