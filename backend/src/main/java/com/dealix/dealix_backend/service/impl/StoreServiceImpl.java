
package com.dealix.dealix_backend.service.impl;

import com.dealix.dealix_backend.dto.request.StoreRequest;
import com.dealix.dealix_backend.dto.response.StoreResponse;
import com.dealix.dealix_backend.entity.Store;
import com.dealix.dealix_backend.repository.StoreRepository;
import com.dealix.dealix_backend.service.StoreService;

import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;

@Service
@Transactional
public class StoreServiceImpl implements StoreService {

    private final StoreRepository storeRepository;
    private final EntityManager entityManager;

    public StoreServiceImpl(
            StoreRepository storeRepository,
            EntityManager entityManager
    ) {
        this.storeRepository = storeRepository;
        this.entityManager = entityManager;
    }

    @Override
    public List<StoreResponse> getAllStores() {
        return storeRepository.findAllByIsActiveTrueOrderByNameAsc()
                .stream()
                .map(StoreResponse::from)
                .toList();
    }

    @Override
    public StoreResponse getStoreById(Long id) {
        Store store = findActiveStore(id);
        return StoreResponse.from(store);
    }

    @Override
    public StoreResponse createStore(StoreRequest request) {

        String slug = normalizeSlug(request.slug());

        if (storeRepository.existsBySlug(slug)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Store slug already exists"
            );
        }

        Store store = new Store(
                request.name().trim(),
                slug,
                request.websiteUrl(),
                request.logoUrl()
        );

        storeRepository.saveAndFlush(store);
        entityManager.refresh(store);

        return StoreResponse.from(store);
    }

    @Override
    public StoreResponse updateStore(Long id, StoreRequest request) {

        Store store = findActiveStore(id);

        String slug = normalizeSlug(request.slug());

        if (storeRepository.existsBySlugAndIdNot(slug, id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Store slug already exists"
            );
        }

        store.updateDetails(
                request.name().trim(),
                slug,
                request.websiteUrl(),
                request.logoUrl()
        );

        storeRepository.saveAndFlush(store);
        entityManager.refresh(store);

        return StoreResponse.from(store);
    }

    @Override
    public void deleteStore(Long id) {

        Store store = findActiveStore(id);

        store.deactivate();

        storeRepository.save(store);
    }

    private Store findActiveStore(Long id) {
        return storeRepository.findByIdAndIsActiveTrue(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Store not found"
                ));
    }

    private String normalizeSlug(String slug) {
        return slug.trim().toLowerCase(Locale.ROOT);
    }
}
