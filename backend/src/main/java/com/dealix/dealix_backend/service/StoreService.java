
package com.dealix.dealix_backend.service;

import com.dealix.dealix_backend.dto.request.StoreRequest;
import com.dealix.dealix_backend.dto.response.StoreResponse;

import java.util.List;

public interface StoreService {

    List<StoreResponse> getAllStores();

    StoreResponse getStoreById(Long id);

    StoreResponse createStore(StoreRequest request);

    StoreResponse updateStore(Long id, StoreRequest request);

    void deleteStore(Long id);
}
