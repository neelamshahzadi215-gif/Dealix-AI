package com.dealix.dealix_backend.service;

import com.dealix.dealix_backend.dto.request.ProductRequest;
import com.dealix.dealix_backend.dto.response.ProductResponse;

import java.util.List;
import java.util.Optional;

public interface ProductService {

    List<ProductResponse> getAllProducts();

    Optional<ProductResponse> getProductById(Long id);

    ProductResponse createProduct(ProductRequest request);

    Optional<ProductResponse> updateProduct(Long id, ProductRequest request);

    boolean deleteProduct(Long id);

    List<ProductResponse> searchProducts(String keyword);
}

