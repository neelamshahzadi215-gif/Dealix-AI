CREATE TABLE product_variants (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    product_id BIGINT UNSIGNED NOT NULL,
    variant_key VARCHAR(191) NOT NULL,
    storage_gb INT UNSIGNED DEFAULT NULL,
    ram_gb INT UNSIGNED DEFAULT NULL,
    color VARCHAR(100) DEFAULT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),
    UNIQUE KEY uk_product_variant_key (product_id, variant_key),
    KEY idx_variants_product_status (product_id, status),

    CONSTRAINT fk_variants_product
        FOREIGN KEY (product_id) REFERENCES products(id)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci;

ALTER TABLE product_offers
    ADD COLUMN variant_id BIGINT UNSIGNED DEFAULT NULL,
    ADD KEY idx_offers_variant_status (variant_id, status),
    ADD CONSTRAINT fk_offers_variant
        FOREIGN KEY (variant_id) REFERENCES product_variants(id)
        ON DELETE SET NULL;
