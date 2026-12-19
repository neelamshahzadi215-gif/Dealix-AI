
package com.dealix.dealix_backend.service.scraping;

import com.dealix.dealix_backend.entity.Product;
import com.dealix.dealix_backend.entity.ProductVariant;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class QueryBuilder {

    public SearchQuery build(Product product) {

        if (product == null) {
            throw new IllegalArgumentException("Product is required");
        }

        String brand = clean(product.getBrand());
        String model = clean(product.getModel());
        String barcode = clean(product.getBarcode());
        String productName = clean(product.getName());

        return new SearchQuery(
                brand,
                model,
                List.of(),
                barcode,
                productName
        );
    }

    public SearchQuery build(Product product, ProductVariant variant) {

        if (product == null) {
            throw new IllegalArgumentException("Product is required");
        }

        if (variant == null) {
            throw new IllegalArgumentException("Product variant is required");
        }

        if (product.getId() == null
                || !product.getId().equals(variant.getProductId())) {
            throw new IllegalArgumentException(
                    "Variant does not belong to this product"
            );
        }

        List<String> specs = new ArrayList<>();

        if (variant.getStorageGb() != null) {
            specs.add(variant.getStorageGb() + "GB");
        }

        if (variant.getRamGb() != null) {
            specs.add(variant.getRamGb() + "GB RAM");
        }

        if (variant.getColor() != null
                && !variant.getColor().isBlank()) {
            specs.add(variant.getColor().trim());
        }

        String freeText = clean(product.getName());

        if (!specs.isEmpty()) {
            freeText += " " + String.join(" ", specs);
        }

        return new SearchQuery(
                clean(product.getBrand()),
                clean(product.getModel()),
                List.copyOf(specs),
                clean(product.getBarcode()),
                freeText
        );
    }

    private String clean(String value) {
        return value == null ? "" : value.trim();
    }
}
