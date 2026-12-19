
package com.dealix.dealix_backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BarcodeScanRequest(

        @NotBlank(message = "Barcode is required")
        @Size(max = 100, message = "Barcode cannot exceed 100 characters")
        String barcode

) {
}
