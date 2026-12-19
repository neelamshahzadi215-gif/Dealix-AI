
package com.dealix.dealix_backend.service.impl;

import com.dealix.dealix_backend.dto.response.ScrapeLogResponse;
import com.dealix.dealix_backend.entity.ScrapeLog;
import com.dealix.dealix_backend.repository.ScrapeLogRepository;
import com.dealix.dealix_backend.service.ScrapeLogService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class ScrapeLogServiceImpl implements ScrapeLogService {

    private final ScrapeLogRepository scrapeLogRepository;

    public ScrapeLogServiceImpl(
            ScrapeLogRepository scrapeLogRepository
    ) {
        this.scrapeLogRepository = scrapeLogRepository;
    }

    @Override
    public ScrapeLogResponse saveLog(
            String storeCode,
            String status,
            Long durationMs,
            Integer offersCount,
            String errorMessage
    ) {
        ScrapeLog log = new ScrapeLog(
                storeCode,
                status,
                durationMs,
                offersCount,
                errorMessage
        );

        ScrapeLog savedLog = scrapeLogRepository.save(log);

        return ScrapeLogResponse.from(savedLog);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ScrapeLogResponse> getRecentLogs() {
        return scrapeLogRepository
                .findTop50ByOrderByCreatedAtDesc()
                .stream()
                .map(ScrapeLogResponse::from)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ScrapeLogResponse> getLogsByStore(String storeCode) {
        return scrapeLogRepository
                .findByStoreCodeOrderByCreatedAtDesc(storeCode)
                .stream()
                .map(ScrapeLogResponse::from)
                .toList();
    }
}
