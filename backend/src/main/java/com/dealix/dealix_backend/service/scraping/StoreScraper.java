
package com.dealix.dealix_backend.service.scraping;

import java.util.List;

public interface StoreScraper {

    String storeCode();

    boolean isEnabled();

    List<RawOffer> search(SearchQuery query);
}
