
package com.dealix.dealix_backend.service.impl;

import com.dealix.dealix_backend.dto.response.PriceComparisonResponse;
import com.dealix.dealix_backend.entity.Product;
import com.dealix.dealix_backend.entity.ProductOffer;
import com.dealix.dealix_backend.entity.ProductVariant;
import com.dealix.dealix_backend.entity.Store;
import com.dealix.dealix_backend.repository.ProductRepository;
import com.dealix.dealix_backend.repository.ProductOfferRepository;
import com.dealix.dealix_backend.repository.ProductVariantRepository;
import com.dealix.dealix_backend.repository.StoreRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PriceComparisonServiceImplTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private ProductOfferRepository offerRepository;

    @Mock
    private ProductVariantRepository variantRepository;

    @Mock
    private StoreRepository storeRepository;

    @InjectMocks
    private PriceComparisonServiceImpl comparisonService;

    private Product product;
    private ProductVariant variant256;
    private ProductOffer offer256;
    private Store store;

    @BeforeEach
    void setUp() {
        product = mock(Product.class);
        variant256 = mock(ProductVariant.class);
        offer256 = mock(ProductOffer.class);
        store = mock(Store.class);
    }

    private void mockActiveProductAndVariant() {

        when(productRepository.findByIdAndStatus(4L, "ACTIVE"))
                .thenReturn(Optional.of(product));

        when(variantRepository.findByIdAndProductIdAndStatus(
                10L, 4L, "ACTIVE"
        )).thenReturn(Optional.of(variant256));

        when(variant256.getId()).thenReturn(10L);
    }

    private void mockProductDetails() {
        when(product.getId()).thenReturn(4L);
        when(product.getName()).thenReturn("Samsung Galaxy S26");
    }

    private void mockOfferAndActiveStore() {

        when(offer256.getId()).thenReturn(100L);
        when(offer256.getStoreId()).thenReturn(2L);
        when(offer256.getListingTitle())
                .thenReturn("Samsung Galaxy S26 256GB");
        when(offer256.getSellerName()).thenReturn("Seller A");
        when(offer256.getListingUrl())
                .thenReturn("https://example.com/product");
        when(offer256.getPrice()).thenReturn(new BigDecimal("250000"));
        when(offer256.getShippingCost()).thenReturn(new BigDecimal("500"));
        when(offer256.getCurrency()).thenReturn("PKR");
        when(offer256.getAvailability()).thenReturn("IN_STOCK");

        when(storeRepository.findByIdAndIsActiveTrue(2L))
                .thenReturn(Optional.of(store));

        when(store.getId()).thenReturn(2L);
        when(store.getName()).thenReturn("PriceOye");
    }

    @Test
    void shouldCompareOffersForSelectedVariantOnly() {

        mockActiveProductAndVariant();
        mockProductDetails();
        mockOfferAndActiveStore();

        when(offerRepository
                .findAllByProductIdAndVariantIdAndStatusOrderByPriceAsc(
                        4L, 10L, "ACTIVE"
                )).thenReturn(List.of(offer256));

        PriceComparisonResponse response =
                comparisonService.comparePrices(4L, 10L);

        assertEquals(4L, response.productId());
        assertEquals("Samsung Galaxy S26", response.productName());
        assertEquals("PKR", response.currency());
        assertEquals(new BigDecimal("250500"), response.lowestTotalPrice());

        assertEquals(1, response.offers().size());
        assertEquals(100L, response.offers().get(0).offerId());
        assertEquals(1, response.offers().get(0).rank());

        verify(offerRepository)
                .findAllByProductIdAndVariantIdAndStatusOrderByPriceAsc(
                        4L, 10L, "ACTIVE"
                );
    }

    @Test
    void shouldReturnNotFoundWhenProductDoesNotExist() {

        when(productRepository.findByIdAndStatus(4L, "ACTIVE"))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> comparisonService.comparePrices(4L, 10L)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());

        verifyNoInteractions(variantRepository, offerRepository);
    }

    @Test
    void shouldReturnNotFoundWhenVariantIsInactiveOrDoesNotBelongToProduct() {

        when(productRepository.findByIdAndStatus(4L, "ACTIVE"))
                .thenReturn(Optional.of(product));

        when(variantRepository.findByIdAndProductIdAndStatus(
                10L, 4L, "ACTIVE"
        )).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> comparisonService.comparePrices(4L, 10L)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());

        verifyNoInteractions(offerRepository);
    }

    @Test
    void shouldIgnoreOffersFromInactiveStores() {

        mockActiveProductAndVariant();

        when(offerRepository
                .findAllByProductIdAndVariantIdAndStatusOrderByPriceAsc(
                        4L, 10L, "ACTIVE"
                )).thenReturn(List.of(offer256));

        when(offer256.getStoreId()).thenReturn(2L);

        when(storeRepository.findByIdAndIsActiveTrue(2L))
                .thenReturn(Optional.empty());

        PriceComparisonResponse response =
                comparisonService.comparePrices(4L, 10L);

        assertTrue(response.offers().isEmpty());
        assertNull(response.currency());
        assertNull(response.lowestTotalPrice());
    }

    @Test
    void shouldRejectOffersWithDifferentCurrencies() {

        mockActiveProductAndVariant();
        mockOfferAndActiveStore();

        ProductOffer secondOffer = mock(ProductOffer.class);
        Store secondStore = mock(Store.class);

        when(offerRepository
                .findAllByProductIdAndVariantIdAndStatusOrderByPriceAsc(
                        4L, 10L, "ACTIVE"
                )).thenReturn(List.of(offer256, secondOffer));

        when(secondOffer.getStoreId()).thenReturn(3L);
        when(secondOffer.getPrice()).thenReturn(new BigDecimal("260000"));
        when(secondOffer.getShippingCost()).thenReturn(BigDecimal.ZERO);
        when(secondOffer.getCurrency()).thenReturn("USD");

        when(storeRepository.findByIdAndIsActiveTrue(3L))
                .thenReturn(Optional.of(secondStore));

        when(secondStore.getId()).thenReturn(3L);
        when(secondStore.getName()).thenReturn("Store B");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> comparisonService.comparePrices(4L, 10L)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }
}
