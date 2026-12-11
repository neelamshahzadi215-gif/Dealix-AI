package com.dealix.dealix_backend.controller;

import com.dealix.dealix_backend.dto.AIProductIdentificationResponse;
import com.dealix.dealix_backend.service.GeminiImageService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/search")
public class ImageScanController {

    private final GeminiImageService geminiImageService;

    public ImageScanController(GeminiImageService geminiImageService) {
        this.geminiImageService = geminiImageService;
    }

    @PostMapping(value = "/scan", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AIProductIdentificationResponse> scanProductImage(
            @RequestPart("image") MultipartFile image,
            @RequestParam(value = "barcode", required = false) String barcode,
            @RequestParam(value = "ocrText", required = false) String ocrText
    ) {
        AIProductIdentificationResponse response =
                geminiImageService.identifyAndMatchProduct(image, barcode, ocrText);
        return ResponseEntity.ok(response);
    }
}