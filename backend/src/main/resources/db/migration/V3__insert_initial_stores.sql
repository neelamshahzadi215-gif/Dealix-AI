
-- Activate existing Daraz and PriceOye records.
UPDATE stores
SET is_active = TRUE,
    updated_at = CURRENT_TIMESTAMP
WHERE slug IN ('daraz', 'priceoye');

-- Insert the five initial stores without duplicating existing slugs.
INSERT INTO stores (
    name,
    slug,
    website_url,
    logo_url,
    is_active,
    created_at,
    updated_at
)
SELECT
    new_store.name,
    new_store.slug,
    new_store.website_url,
    NULL,
    TRUE,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
FROM (
    SELECT 'Daraz' AS name, 'daraz' AS slug,
           'https://www.daraz.pk' AS website_url
    UNION ALL
    SELECT 'PriceOye', 'priceoye',
           'https://priceoye.pk'
    UNION ALL
    SELECT 'Telemart', 'telemart',
           'https://www.telemart.pk'
    UNION ALL
    SELECT 'Mega.pk', 'mega',
           'https://www.mega.pk'
    UNION ALL
    SELECT 'Shophive', 'shophive',
           'https://www.shophive.com'
) AS new_store
WHERE NOT EXISTS (
    SELECT 1
    FROM stores existing_store
    WHERE existing_store.slug = new_store.slug
);
