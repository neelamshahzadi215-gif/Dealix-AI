
package com.dealix.dealix_backend.service.matching;

import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
public class TitleNormalizer {

    public String normalize(String title) {

        if (title == null || title.isBlank()) {
            return "";
        }

        return title
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim()
                .replaceAll("(\\d+)\\s+(gb|tb|mb)", "$1$2")
                .replaceAll("(\\d+)\\s+(ram)", "$1$2");
    }
}
