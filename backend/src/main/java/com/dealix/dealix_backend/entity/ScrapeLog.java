
package com.dealix.dealix_backend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "scrape_logs")
public class ScrapeLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "store_code", nullable = false, length = 50)
    private String storeCode;

    @Column(nullable = false, length = 30)
    private String status;

    @Column(name = "duration_ms", nullable = false)
    private Long durationMs;

    @Column(name = "offers_count", nullable = false)
    private Integer offersCount;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected ScrapeLog() {
    }

    public ScrapeLog(
            String storeCode,
            String status,
            Long durationMs,
            Integer offersCount,
            String errorMessage
    ) {
        this.storeCode = storeCode;
        this.status = status;
        this.durationMs = durationMs;
        this.offersCount = offersCount;
        this.errorMessage = errorMessage;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public String getStoreCode() {
        return storeCode;
    }

    public String getStatus() {
        return status;
    }

    public Long getDurationMs() {
        return durationMs;
    }

    public Integer getOffersCount() {
        return offersCount;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
