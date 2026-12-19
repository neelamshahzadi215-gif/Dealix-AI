package com.dealix.dealix_backend.dto.response;

import com.dealix.dealix_backend.entity.PriceHistory;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PriceHistoryResponse(
        Long id,
        Long offerId,
        BigDecimal price,
        BigDecimal shippingCost,
        String currency,
        LocalDateTime recordedAt
) {

    public static PriceHistoryResponse from(PriceHistory history) {
        return new PriceHistoryResponse(
                history.getId(),
                history.getOfferId(),
                history.getPrice(),
                history.getShippingCost(),
                history.getCurrency(),
                history.getRecordedAt()
        );
    }
}