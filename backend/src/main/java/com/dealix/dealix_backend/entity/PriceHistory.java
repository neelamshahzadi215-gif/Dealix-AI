package com.dealix.dealix_backend.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "price_history")
public class PriceHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "offer_id", nullable = false)
    private Long offerId;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(name = "shipping_cost", nullable = false, precision = 12, scale = 2)
    private BigDecimal shippingCost;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "recorded_at", insertable = false, updatable = false)
    private LocalDateTime recordedAt;

    protected PriceHistory() {
    }

    public PriceHistory(
            Long offerId,
            BigDecimal price,
            BigDecimal shippingCost,
            String currency
    ) {
        this.offerId = offerId;
        this.price = price;
        this.shippingCost = shippingCost;
        this.currency = currency;
    }

    public Long getId() {
        return id;
    }

    public Long getOfferId() {
        return offerId;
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

    public LocalDateTime getRecordedAt() {
        return recordedAt;
    }
}