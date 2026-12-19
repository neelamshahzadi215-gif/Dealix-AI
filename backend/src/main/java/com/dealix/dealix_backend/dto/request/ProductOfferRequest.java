
package com.dealix.dealix_backend.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ProductOfferRequest(

        @NotNull
        Long productId,

        @NotNull
        Long storeId,

        @Size(max = 191)
        String externalListingId,

        @NotBlank
        @Size(max = 500)
        String listingTitle,

        @Size(max = 200)
        String sellerName,

        @NotBlank
        @Size(max = 2048)
        String listingUrl,

        @NotNull
        @DecimalMin(value = "0.00")
        BigDecimal price,

        @NotNull
        @DecimalMin(value = "0.00")
        BigDecimal shippingCost,

        @NotBlank
        @Pattern(regexp = "^[A-Za-z]{3}$")
        String currency,

        @NotBlank
        @Pattern(
                regexp = "^(IN_STOCK|OUT_OF_STOCK|UNKNOWN)$",
                message = "Availability must be IN_STOCK, OUT_OF_STOCK or UNKNOWN"
        )
        String availability

) {
}
