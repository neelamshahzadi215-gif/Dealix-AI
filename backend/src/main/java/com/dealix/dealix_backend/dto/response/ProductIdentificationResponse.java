
package com.dealix.dealix_backend.dto.response;

import com.dealix.dealix_backend.entity.Product;

public record ProductIdentificationResponse(
        String identificationMethod,
        String message,
        ProductResponse product
) {

    public static ProductIdentificationResponse fromBarcode(Product product) {
        return new ProductIdentificationResponse(
                "BARCODE",
                "Product identified successfully",
                ProductResponse.from(product)
        );
    }
}
