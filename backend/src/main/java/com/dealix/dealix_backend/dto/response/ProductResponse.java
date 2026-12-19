
package com.dealix.dealix_backend.dto.response;

import com.dealix.dealix_backend.entity.Product;
import java.time.LocalDateTime;

public record ProductResponse(
        Long id,
        Long categoryId,
        String name,
        String brand,
        String model,
        String barcode,
        String description,
        String imageUrl,
        String status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static ProductResponse from(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getCategoryId(),
                product.getName(),
                product.getBrand(),
                product.getModel(),
                product.getBarcode(),
                product.getDescription(),
                product.getImageUrl(),
                product.getStatus(),
                product.getCreatedAt(),
                product.getUpdatedAt()
        );
    }
}
