
package com.dealix.dealix_backend.service;

import com.dealix.dealix_backend.dto.response.ScrapeLogResponse;

import java.util.List;

public interface ScrapeLogService {

    ScrapeLogResponse saveLog(
            String storeCode,
            String status,
            Long durationMs,
            Integer offersCount,
            String errorMessage
    );

    List<ScrapeLogResponse> getRecentLogs();

    List<ScrapeLogResponse> getLogsByStore(String storeCode);
}
