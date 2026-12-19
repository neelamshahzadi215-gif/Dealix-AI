package com.dealix.dealix_backend.controller;

import com.dealix.dealix_backend.dto.response.PriceHistoryResponse;
import com.dealix.dealix_backend.service.PriceHistoryService;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/offers/{offerId}/price-history")
public class PriceHistoryController {

    private final PriceHistoryService historyService;

    public PriceHistoryController(PriceHistoryService historyService) {
        this.historyService = historyService;
    }

    @GetMapping
    public List<PriceHistoryResponse> getHistory(
            @PathVariable Long offerId
    ) {
        return historyService.getHistoryByOfferId(offerId);
    }
}