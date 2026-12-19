
package com.dealix.dealix_backend.repository;

import com.dealix.dealix_backend.entity.ScrapeLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ScrapeLogRepository
        extends JpaRepository<ScrapeLog, Long> {

    List<ScrapeLog> findTop50ByOrderByCreatedAtDesc();

    List<ScrapeLog> findByStoreCodeOrderByCreatedAtDesc(
            String storeCode
    );
}
