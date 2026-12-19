
package com.dealix.dealix_backend.service;

import com.dealix.dealix_backend.dto.response.ProductIdentificationResponse;

public interface ProductIdentificationService {

    ProductIdentificationResponse identifyByBarcode(String barcode);

}
