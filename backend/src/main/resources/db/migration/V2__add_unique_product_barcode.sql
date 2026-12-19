ALTER TABLE products
ADD CONSTRAINT uk_products_barcode UNIQUE (barcode);