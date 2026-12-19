package com.dealix.dealix_backend.service;

import com.dealix.dealix_backend.dto.AIProductIdentificationResponse;
import org.springframework.web.multipart.MultipartFile;

public interface GeminiImageService {

    AIProductIdentificationResponse identifyAndMatchProduct(
            MultipartFile image,
            String barcodeHint,
            String ocrHint
    );
}