package com.dealix.dealix_backend.controller;

import com.dealix.dealix_backend.dto.response.SearchResponse;
import com.dealix.dealix_backend.service.SearchService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/search")
public class SearchController {

    private final SearchService searchService;

    public SearchController(SearchService searchService) {
        this.searchService = searchService;
    }

    @GetMapping
    public ResponseEntity<SearchResponse> search(
            @RequestParam("query") String query
    ) {
        return ResponseEntity.ok(searchService.search(query));
    }
}