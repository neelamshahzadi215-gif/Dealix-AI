
package com.dealix.dealix_backend.repository;

import com.dealix.dealix_backend.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    List<Product> findAllByStatusOrderByCreatedAtDesc(String status);

    Optional<Product> findByIdAndStatus(Long id, String status);

    boolean existsByBarcode(String barcode);

    boolean existsByBarcodeAndIdNot(String barcode, Long id);

    Optional<Product> findByBarcodeAndStatus(String barcode, String status);

    List<Product> findByStatusAndNameContainingIgnoreCaseOrStatusAndBrandContainingIgnoreCaseOrStatusAndBarcodeContaining(
            String status1,
            String name,
            String status2,
            String brand,
            String status3,
            String barcode
    );
}
