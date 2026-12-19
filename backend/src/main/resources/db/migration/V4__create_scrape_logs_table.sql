
CREATE TABLE scrape_logs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    store_code VARCHAR(50) NOT NULL,
    status VARCHAR(30) NOT NULL,
    duration_ms BIGINT NOT NULL DEFAULT 0,
    offers_count INT NOT NULL DEFAULT 0,
    error_message TEXT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (id),
    INDEX idx_scrape_logs_store_code (store_code),
    INDEX idx_scrape_logs_created_at (created_at)
) ENGINE=InnoDB;
