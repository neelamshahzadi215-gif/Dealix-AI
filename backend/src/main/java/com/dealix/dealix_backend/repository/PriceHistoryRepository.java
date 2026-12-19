package com.dealix.dealix_backend.repository;

import com.dealix.dealix_backend.entity.PriceHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PriceHistoryRepository
        extends JpaRepository<PriceHistory, Long> {

    List<PriceHistory> findAllByOfferIdOrderByRecordedAtAscIdAsc(
            Long offerId
    );
}