package com.dealix.dealix_backend.repository;

import com.dealix.dealix_backend.entity.Store;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StoreRepository extends JpaRepository<Store, Long> {

    List<Store> findAllByIsActiveTrueOrderByNameAsc();

    Optional<Store> findByIdAndIsActiveTrue(Long id);

    Optional<Store> findBySlugAndIsActiveTrue(String slug);

    boolean existsBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, Long id);
}