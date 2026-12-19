package com.dealix.dealix_backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProductRequest(

        @NotBlank
        @Size(max = 255)
        String name,

        @Size(max = 150)
        String brand,

        @Size(max = 150)
        String model,

        @Size(max = 64)
        String barcode,

        String description,

        @Size(max = 2048)
        String imageUrl,

        Long categoryId
) {
}