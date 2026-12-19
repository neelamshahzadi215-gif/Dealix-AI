
package com.dealix.dealix_backend.dto.response;

import com.dealix.dealix_backend.entity.ScrapeLog;

import java.time.LocalDateTime;

public record ScrapeLogResponse(
        Long id,
        String storeCode,
        String status,
        Long durationMs,
        Integer offersCount,
        String errorMessage,
        LocalDateTime createdAt
) {

    public static ScrapeLogResponse from(ScrapeLog log) {
        return new ScrapeLogResponse(
                log.getId(),
                log.getStoreCode(),
                log.getStatus(),
                log.getDurationMs(),
                log.getOffersCount(),
                log.getErrorMessage(),
                log.getCreatedAt()
        );
    }
}
