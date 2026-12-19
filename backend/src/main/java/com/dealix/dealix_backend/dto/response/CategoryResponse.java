
package com.dealix.dealix_backend.dto.response;

import com.dealix.dealix_backend.entity.Category;

import java.time.LocalDateTime;

public record CategoryResponse(

        Long id,
        String name,
        String slug,
        String description,
        Boolean isActive,
        LocalDateTime createdAt,
        LocalDateTime updatedAt

) {

    public static CategoryResponse from(Category category) {

        return new CategoryResponse(
                category.getId(),
                category.getName(),
                category.getSlug(),
                category.getDescription(),
                category.getIsActive(),
                category.getCreatedAt(),
                category.getUpdatedAt()
        );
    }
}
