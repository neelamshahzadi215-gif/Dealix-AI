
package com.dealix.dealix_backend.controller;

import com.dealix.dealix_backend.dto.request.ProductOfferRequest;
import com.dealix.dealix_backend.dto.response.ProductOfferResponse;
import com.dealix.dealix_backend.service.ProductOfferService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/offers")
public class ProductOfferController {

    private final ProductOfferService offerService;

    public ProductOfferController(ProductOfferService offerService) {
        this.offerService = offerService;
    }

    @GetMapping
    public ResponseEntity<List<ProductOfferResponse>> getAllOffers() {
        return ResponseEntity.ok(offerService.getAllOffers());
    }

    @GetMapping("/product/{productId}")
    public ResponseEntity<List<ProductOfferResponse>> getOffersByProduct(
            @PathVariable Long productId
    ) {
        return ResponseEntity.ok(
                offerService.getOffersByProduct(productId)
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProductOfferResponse> getOfferById(
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(offerService.getOfferById(id));
    }

    @PostMapping
    public ResponseEntity<ProductOfferResponse> createOffer(
            @Valid @RequestBody ProductOfferRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(offerService.createOffer(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ProductOfferResponse> updateOffer(
            @PathVariable Long id,
            @Valid @RequestBody ProductOfferRequest request
    ) {
        return ResponseEntity.ok(
                offerService.updateOffer(id, request)
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteOffer(
            @PathVariable Long id
    ) {
        offerService.deleteOffer(id);
        return ResponseEntity.noContent().build();
    }
}
