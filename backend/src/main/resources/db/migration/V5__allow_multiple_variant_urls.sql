-- Allow multiple variants to share the same product URL.
ALTER TABLE product_offers
    DROP INDEX uk_offer_url_hash;

-- Keep URL hash searchable, but no longer unique.
CREATE INDEX idx_offers_store_url_hash
    ON product_offers (store_id, normalized_url_hash);