
package com.dealix.dealix_backend.service.scraping;

import java.util.List;

public record SearchQuery(
        String brand,
        String model,
        List<String> specs,
        String barcode,
        String freeText
) {}
