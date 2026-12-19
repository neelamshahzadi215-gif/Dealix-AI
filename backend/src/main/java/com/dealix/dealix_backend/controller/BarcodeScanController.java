
package com.dealix.dealix_backend.controller;

import com.dealix.dealix_backend.dto.request.BarcodeScanRequest;
import com.dealix.dealix_backend.dto.response.ProductIdentificationResponse;
import com.dealix.dealix_backend.service.ProductIdentificationService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/products")
public class BarcodeScanController {

    private final ProductIdentificationService identificationService;

    public BarcodeScanController(
            ProductIdentificationService identificationService
    ) {
        this.identificationService = identificationService;
    }

    @PostMapping("/scan/barcode")
    public ResponseEntity<ProductIdentificationResponse> scanBarcode(
            @Valid @RequestBody BarcodeScanRequest request
    ) {

        ProductIdentificationResponse response =
                identificationService.identifyByBarcode(request.barcode());

        return ResponseEntity.ok(response);
    }
}
