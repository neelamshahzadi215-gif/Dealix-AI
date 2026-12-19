package com.dealix.dealix_backend.service;

import com.dealix.dealix_backend.dto.response.SearchResponse;

public interface SearchService {

    SearchResponse search(String query);
}