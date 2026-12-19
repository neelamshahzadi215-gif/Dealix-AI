
package com.dealix.dealix_backend.service.impl;

import com.dealix.dealix_backend.dto.response.ProductIdentificationResponse;
import com.dealix.dealix_backend.entity.Product;
import com.dealix.dealix_backend.repository.ProductRepository;
import com.dealix.dealix_backend.service.ProductIdentificationService;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ProductIdentificationServiceImpl implements ProductIdentificationService {

    private final ProductRepository productRepository;

    public ProductIdentificationServiceImpl(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Override
    public ProductIdentificationResponse identifyByBarcode(String barcode) {

        if (barcode == null || barcode.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Barcode is required"
            );
        }

        Product product = productRepository
                .findByBarcodeAndStatus(barcode.trim(), "ACTIVE")
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "No active product found with this barcode"
                ));

        return ProductIdentificationResponse.fromBarcode(product);
    }
}
