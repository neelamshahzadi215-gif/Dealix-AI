package com.dealix.dealix_backend.exception;

import com.dealix.dealix_backend.controller.ImageScanController;
import com.dealix.dealix_backend.dto.ApiErrorResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import java.util.Map;

@RestControllerAdvice(assignableTypes = ImageScanController.class)
public class ImageScanExceptionHandler {

    @ExceptionHandler(ImageScanException.class)
    public ResponseEntity<ApiErrorResponse> handleImageScanException(ImageScanException ex) {
        ApiErrorResponse error = new ApiErrorResponse(
                ex.getCode(),
                ex.getMessage(),
                ex.getDetails()
        );
        return ResponseEntity.status(ex.getStatus()).body(error);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiErrorResponse> handleMaxUploadSize(MaxUploadSizeExceededException ex) {
        ApiErrorResponse error = new ApiErrorResponse(
                "IMAGE_TOO_LARGE",
                "Image size must not exceed 3 MB.",
                Map.of("maxSizeBytes", 3 * 1024 * 1024)
        );
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(error);
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<ApiErrorResponse> handleMissingPart(MissingServletRequestPartException ex) {
        ApiErrorResponse error = new ApiErrorResponse(
                "MISSING_IMAGE",
                "Product image file is required under multipart field 'image'.",
                Map.of("requiredPart", ex.getRequestPartName())
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }
}