package com.dealix.dealix_backend.validator;

import com.dealix.dealix_backend.exception.ImageScanException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Component("geminiImageValidator")
public class ImageValidator {

    public static final long MAX_IMAGE_SIZE_BYTES = 3L * 1024 * 1024; // 3 MB per Backend Design PDF

    private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
            "image/jpeg",
            "image/jpg",
            "image/png"
    );

    public ValidatedImage validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ImageScanException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_IMAGE",
                    "Uploaded image file is empty or missing.",
                    Map.of("allowedTypes", List.of("image/jpeg", "image/png"))
            );
        }

        if (file.getSize() > MAX_IMAGE_SIZE_BYTES) {
            throw new ImageScanException(
                    HttpStatus.PAYLOAD_TOO_LARGE,
                    "IMAGE_TOO_LARGE",
                    "Image size exceeds the maximum allowed limit of 3 MB.",
                    Map.of(
                            "maxSizeBytes", MAX_IMAGE_SIZE_BYTES,
                            "receivedSizeBytes", file.getSize()
                    )
            );
        }

        String contentType = file.getContentType();
        String normalizedMime = contentType != null
                ? contentType.trim().toLowerCase(Locale.ROOT)
                : "";

        if (!ALLOWED_MIME_TYPES.contains(normalizedMime)) {
            throw new ImageScanException(
                    HttpStatus.BAD_REQUEST,
                    "UNSUPPORTED_IMAGE_TYPE",
                    "Only JPEG and PNG images are supported.",
                    Map.of(
                            "receivedType", normalizedMime,
                            "allowedTypes", List.of("image/jpeg", "image/png")
                    )
            );
        }

        byte[] bytes;
        try (InputStream is = file.getInputStream()) {
            bytes = is.readAllBytes();
        } catch (IOException e) {
            throw new ImageScanException(
                    HttpStatus.BAD_REQUEST,
                    "UNREADABLE_IMAGE",
                    "Unable to read uploaded image bytes.",
                    null
            );
        }

        if (bytes.length > MAX_IMAGE_SIZE_BYTES) {
            throw new ImageScanException(
                    HttpStatus.PAYLOAD_TOO_LARGE,
                    "IMAGE_TOO_LARGE",
                    "Image size exceeds the maximum allowed limit of 3 MB.",
                    Map.of("maxSizeBytes", MAX_IMAGE_SIZE_BYTES)
            );
        }

        String verifiedMimeType = detectActualMimeType(bytes);
        if (verifiedMimeType == null) {
            throw new ImageScanException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_IMAGE_SIGNATURE",
                    "File content does not match a valid JPEG or PNG image.",
                    Map.of("allowedTypes", List.of("image/jpeg", "image/png"))
            );
        }

        return new ValidatedImage(bytes, verifiedMimeType);
    }

    private String detectActualMimeType(byte[] data) {
        // JPEG magic bytes: FF D8 FF
        if (data.length >= 3
                && (data[0] & 0xFF) == 0xFF
                && (data[1] & 0xFF) == 0xD8
                && (data[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }

        // PNG magic bytes: 89 50 4E 47 0D 0A 1A 0A
        if (data.length >= 8
                && (data[0] & 0xFF) == 0x89
                && (data[1] & 0xFF) == 0x50
                && (data[2] & 0xFF) == 0x4E
                && (data[3] & 0xFF) == 0x47
                && (data[4] & 0xFF) == 0x0D
                && (data[5] & 0xFF) == 0x0A
                && (data[6] & 0xFF) == 0x1A
                && (data[7] & 0xFF) == 0x0A) {
            return "image/png";
        }

        return null;
    }

    public record ValidatedImage(byte[] bytes, String mimeType) {
    }
}