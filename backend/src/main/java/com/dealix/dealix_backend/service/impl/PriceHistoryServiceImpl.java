package com.dealix.dealix_backend.service.impl;

import com.dealix.dealix_backend.dto.response.PriceHistoryResponse;
import com.dealix.dealix_backend.repository.PriceHistoryRepository;
import com.dealix.dealix_backend.repository.ProductOfferRepository;
import com.dealix.dealix_backend.service.PriceHistoryService;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class PriceHistoryServiceImpl implements PriceHistoryService {

    private final PriceHistoryRepository historyRepository;
    private final ProductOfferRepository offerRepository;

    public PriceHistoryServiceImpl(
            PriceHistoryRepository historyRepository,
            ProductOfferRepository offerRepository
    ) {
        this.historyRepository = historyRepository;
        this.offerRepository = offerRepository;
    }

    @Override
    public List<PriceHistoryResponse> getHistoryByOfferId(Long offerId) {

        if (!offerRepository.existsById(offerId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Product offer not found"
            );
        }

        return historyRepository
                .findAllByOfferIdOrderByRecordedAtAscIdAsc(offerId)
                .stream()
                .map(PriceHistoryResponse::from)
                .toList();
    }
}