package com.dealix.dealix_backend.service;

import com.dealix.dealix_backend.dto.response.PriceHistoryResponse;

import java.util.List;

public interface PriceHistoryService {

    List<PriceHistoryResponse> getHistoryByOfferId(Long offerId);
}