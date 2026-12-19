
package com.dealix.dealix_backend.service.impl;

import com.dealix.dealix_backend.dto.request.ProductRequest;
import com.dealix.dealix_backend.dto.response.ProductResponse;
import com.dealix.dealix_backend.entity.Product;
import com.dealix.dealix_backend.exception.DuplicateBarcodeException;
import com.dealix.dealix_backend.repository.ProductRepository;
import com.dealix.dealix_backend.service.ProductService;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class ProductServiceImpl implements ProductService {

    private final ProductRepository productRepository;

    public ProductServiceImpl(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    private String normalizeBarcode(String barcode) {

        if (barcode == null) {
            return null;
        }

        barcode = barcode.trim();

        return barcode.isEmpty() ? null : barcode;
    }

    @Override
    public ProductResponse createProduct(ProductRequest request) {

        String barcode = normalizeBarcode(request.barcode());

        if (barcode != null && productRepository.existsByBarcode(barcode)) {
            throw new DuplicateBarcodeException(
                    "A product with this barcode already exists."
            );
        }

        Product product = new Product(
                request.categoryId(),
                request.name(),
                request.brand(),
                request.model(),
                barcode,
                request.description(),
                request.imageUrl(),
                "ACTIVE"
        );

        try {
            Product savedProduct = productRepository.save(product);
            return ProductResponse.from(savedProduct);

        } catch (DataIntegrityViolationException exception) {

            if (barcode != null && productRepository.existsByBarcode(barcode)) {
                throw new DuplicateBarcodeException(
                        "A product with this barcode already exists."
                );
            }

            throw exception;
        }
    }

    @Override
    public Optional<ProductResponse> updateProduct(
            Long id,
            ProductRequest request
    ) {

        Optional<Product> existingProduct =
                productRepository.findByIdAndStatus(id, "ACTIVE");

        if (existingProduct.isEmpty()) {
            return Optional.empty();
        }

        String barcode = normalizeBarcode(request.barcode());

        if (barcode != null &&
                productRepository.existsByBarcodeAndIdNot(barcode, id)) {

            throw new DuplicateBarcodeException(
                    "A product with this barcode already exists."
            );
        }

        Product product = existingProduct.get();

        product.updateDetails(
                request.categoryId(),
                request.name(),
                request.brand(),
                request.model(),
                barcode,
                request.description(),
                request.imageUrl()
        );

        try {
            Product updatedProduct = productRepository.save(product);
            return Optional.of(ProductResponse.from(updatedProduct));

        } catch (DataIntegrityViolationException exception) {

            if (barcode != null &&
                    productRepository.existsByBarcodeAndIdNot(barcode, id)) {

                throw new DuplicateBarcodeException(
                        "A product with this barcode already exists."
                );
            }

            throw exception;
        }
    }

    @Override
    public List<ProductResponse> getAllProducts() {

        return productRepository
                .findAllByStatusOrderByCreatedAtDesc("ACTIVE")
                .stream()
                .map(ProductResponse::from)
                .toList();
    }

    @Override
    public Optional<ProductResponse> getProductById(Long id) {

        return productRepository
                .findByIdAndStatus(id, "ACTIVE")
                .map(ProductResponse::from);
    }

    @Override
    public boolean deleteProduct(Long id) {

        Optional<Product> existingProduct =
                productRepository.findByIdAndStatus(id, "ACTIVE");

        if (existingProduct.isEmpty()) {
            return false;
        }

        Product product = existingProduct.get();
        product.deactivate();

        productRepository.save(product);

        return true;
    }

    @Override
    public List<ProductResponse> searchProducts(String keyword) {

        if (keyword == null || keyword.isBlank()) {
            return getAllProducts();
        }

        String searchKeyword = keyword.trim();

        return productRepository
                .findByStatusAndNameContainingIgnoreCaseOrStatusAndBrandContainingIgnoreCaseOrStatusAndBarcodeContaining(
                        "ACTIVE", searchKeyword,
                        "ACTIVE", searchKeyword,
                        "ACTIVE", searchKeyword
                )
                .stream()
                .map(ProductResponse::from)
                .toList();
    }
}
