
package com.dealix.dealix_backend.repository;

import com.dealix.dealix_backend.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {

    // Feature branch methods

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

    // Dev branch methods

    @Query("""
            SELECT p FROM Product p
            LEFT JOIN FETCH p.category
            WHERE p.status = 'ACTIVE'
              AND p.barcode = :barcode
            """)
    Optional<Product> findActiveByBarcode(@Param("barcode") String barcode);

    @Query("""
            SELECT p FROM Product p
            LEFT JOIN FETCH p.category
            WHERE p.status = 'ACTIVE'
              AND (:brand IS NOT NULL AND LOWER(p.brand) = LOWER(:brand))
              AND (:model IS NOT NULL AND LOWER(p.model) = LOWER(:model))
            """)
    List<Product> findActiveByExactBrandAndModel(
            @Param("brand") String brand,
            @Param("model") String model
    );

    @Query("""
            SELECT DISTINCT p FROM Product p
            LEFT JOIN FETCH p.category
            WHERE p.status = 'ACTIVE'
              AND (
                    (:brand IS NOT NULL AND :brand <> '' AND LOWER(p.brand) LIKE LOWER(CONCAT('%', :brand, '%')))
                 OR (:model IS NOT NULL AND :model <> '' AND (
                        LOWER(p.model) LIKE LOWER(CONCAT('%', :model, '%'))
                     OR LOWER(p.name) LIKE LOWER(CONCAT('%', :model, '%'))
                 ))
                 OR (:productName IS NOT NULL AND :productName <> '' AND LOWER(p.name) LIKE LOWER(CONCAT('%', :productName, '%')))
              )
            """)
    List<Product> findActiveCandidates(
            @Param("brand") String brand,
            @Param("model") String model,
            @Param("productName") String productName
    );
}
