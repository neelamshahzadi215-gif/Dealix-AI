package com.dealix.dealix_backend.dto;

public record ApiErrorResponse(
        String code,
        String message,
        Object details
) {
}