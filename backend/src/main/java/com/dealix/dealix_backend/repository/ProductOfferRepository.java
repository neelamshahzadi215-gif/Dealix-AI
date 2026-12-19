
package com.dealix.dealix_backend.repository;

import com.dealix.dealix_backend.entity.ProductOffer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProductOfferRepository extends JpaRepository<ProductOffer, Long> {

    List<ProductOffer> findAllByStatusOrderByCreatedAtDesc(String status);

    List<ProductOffer> findAllByProductIdAndStatusOrderByPriceAsc(
            Long productId,
            String status
    );

    // Retrieve offers for one exact product variant.
    List<ProductOffer> findAllByProductIdAndVariantIdAndStatusOrderByPriceAsc(
            Long productId,
            Long variantId,
            String status
    );

    Optional<ProductOffer> findByIdAndStatus(Long id, String status);

    Optional<ProductOffer> findByStoreIdAndExternalListingId(
            Long storeId,
            String externalListingId
    );

    boolean existsByStoreIdAndExternalListingId(
            Long storeId,
            String externalListingId
    );

    boolean existsByStoreIdAndExternalListingIdAndIdNot(
            Long storeId,
            String externalListingId,
            Long id
    );
}
