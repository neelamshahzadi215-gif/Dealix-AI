
package com.dealix.dealix_backend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "stores")
public class Store {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false, length = 160, unique = true)
    private String slug;

    @Column(name = "website_url", length = 2048)
    private String websiteUrl;

    @Column(name = "logo_url", length = 2048)
    private String logoUrl;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    public Store() {
    }

    public Store(String name, String slug, String websiteUrl, String logoUrl) {
        this.name = name;
        this.slug = slug;
        this.websiteUrl = websiteUrl;
        this.logoUrl = logoUrl;
        this.isActive = true;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getSlug() {
        return slug;
    }

    public String getWebsiteUrl() {
        return websiteUrl;
    }

    public String getLogoUrl() {
        return logoUrl;
    }

    public Boolean getIsActive() {
        return isActive;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void updateDetails(
            String name,
            String slug,
            String websiteUrl,
            String logoUrl
    ) {
        this.name = name;
        this.slug = slug;
        this.websiteUrl = websiteUrl;
        this.logoUrl = logoUrl;
    }

    public void deactivate() {
        this.isActive = false;
    }
}
