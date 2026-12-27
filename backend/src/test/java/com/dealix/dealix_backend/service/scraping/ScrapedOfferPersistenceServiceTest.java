
package com.dealix.dealix_backend.service.scraping;

import com.dealix.dealix_backend.entity.Product;
import com.dealix.dealix_backend.entity.ProductOffer;
import com.dealix.dealix_backend.entity.ProductVariant;
import com.dealix.dealix_backend.entity.Store;
import com.dealix.dealix_backend.repository.ProductOfferRepository;
import com.dealix.dealix_backend.repository.ProductRepository;
import com.dealix.dealix_backend.repository.PriceHistoryRepository;
import com.dealix.dealix_backend.repository.ProductVariantRepository;
import com.dealix.dealix_backend.repository.StoreRepository;
import com.dealix.dealix_backend.service.matching.ProductMatcher;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ScrapedOfferPersistenceServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private StoreRepository storeRepository;

    @Mock
    private ProductOfferRepository productOfferRepository;

    @Mock
    private PriceHistoryRepository priceHistoryRepository;

    @Mock
    private ProductVariantRepository productVariantRepository;

    @Mock
    private ProductMatcher productMatcher;

    @InjectMocks
    private ScrapedOfferPersistenceService service;

    private Product product;
    private Store store;

    @BeforeEach
    void setUp() {
        product = mock(Product.class);
        store = mock(Store.class);

        lenient().when(product.getId()).thenReturn(4L);
        lenient().when(store.getId()).thenReturn(2L);

        lenient().when(productRepository.findByIdAndStatus(4L, "ACTIVE"))
                .thenReturn(Optional.of(product));

        lenient().when(storeRepository.findBySlugAndIsActiveTrue("priceoye"))
                .thenReturn(Optional.of(store));

        lenient().when(productMatcher.isMatch(any(Product.class), any(RawOffer.class)))
                .thenReturn(true);

        lenient().when(productVariantRepository
                .findAllByProductIdAndStatusOrderByStorageGbAsc(4L, "ACTIVE"))
                .thenReturn(List.of());

        // A mocked repository must return the saved entity, just like JPA does.
        lenient().when(productOfferRepository.saveAndFlush(any(ProductOffer.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void shouldSaveOfferForExactSelectedVariant() {
        ProductVariant variant = createVariant(1L, 256, 12, "Black");
        mockActiveVariant(variant);

        RawOffer rawOffer = createOffer(
                "S26-256-BLACK",
                "Samsung Galaxy S26 256GB 12GB RAM Black"
        );

        int result = service.saveOffersForVariant(
                4L, "priceoye", 1L, List.of(rawOffer)
        );

        assertEquals(1, result);

        ArgumentCaptor<ProductOffer> captor =
                ArgumentCaptor.forClass(ProductOffer.class);

        verify(productOfferRepository).saveAndFlush(captor.capture());

        assertEquals(4L, captor.getValue().getProductId());
        assertEquals(2L, captor.getValue().getStoreId());
        assertEquals(1L, captor.getValue().getVariantId());

        verify(priceHistoryRepository).save(any());
    }

    @Test
    void shouldRejectOfferWithDifferentStorage() {
        ProductVariant variant = createVariant(1L, 256, 12, "Black");
        mockActiveVariant(variant);

        RawOffer rawOffer = createOffer(
                "S26-512",
                "Samsung Galaxy S26 512GB 12GB RAM Black"
        );

        int result = service.saveOffersForVariant(
                4L, "priceoye", 1L, List.of(rawOffer)
        );

        assertEquals(0, result);
        verify(productOfferRepository, never()).saveAndFlush(any());
        verify(priceHistoryRepository, never()).save(any());
    }

    @Test
    void shouldRejectOfferWithWrongRam() {
        ProductVariant variant = createVariant(1L, 256, 12, "Black");
        mockActiveVariant(variant);

        RawOffer rawOffer = createOffer(
                "S26-WRONG-RAM",
                "Samsung Galaxy S26 256GB 8GB RAM Black"
        );

        int result = service.saveOffersForVariant(
                4L, "priceoye", 1L, List.of(rawOffer)
        );

        assertEquals(0, result);
        verify(productOfferRepository, never()).saveAndFlush(any());
    }

    @Test
    void shouldRejectOfferWithWrongColor() {
        ProductVariant variant = createVariant(1L, 256, 12, "Black");
        mockActiveVariant(variant);

        RawOffer rawOffer = createOffer(
                "S26-WRONG-COLOR",
                "Samsung Galaxy S26 256GB 12GB RAM Blue"
        );

        int result = service.saveOffersForVariant(
                4L, "priceoye", 1L, List.of(rawOffer)
        );

        assertEquals(0, result);
        verify(productOfferRepository, never()).saveAndFlush(any());
    }

    @Test
    void shouldRejectOfferWhenStorageIsMissing() {
        ProductVariant variant = createVariant(1L, 256, 12, "Black");
        mockActiveVariant(variant);

        RawOffer rawOffer = createOffer(
                "S26-NO-STORAGE",
                "Samsung Galaxy S26 12GB RAM Black"
        );

        int result = service.saveOffersForVariant(
                4L, "priceoye", 1L, List.of(rawOffer)
        );

        assertEquals(0, result);
        verify(productOfferRepository, never()).saveAndFlush(any());
    }

    @Test
    void shouldRejectOfferWhenRamIsMissing() {
        ProductVariant variant = createVariant(1L, 256, 12, "Black");
        mockActiveVariant(variant);

        RawOffer rawOffer = createOffer(
                "S26-NO-RAM",
                "Samsung Galaxy S26 256GB Black"
        );

        int result = service.saveOffersForVariant(
                4L, "priceoye", 1L, List.of(rawOffer)
        );

        assertEquals(0, result);
        verify(productOfferRepository, never()).saveAndFlush(any());
    }

    @Test
    void shouldRejectOfferWhenColorIsMissing() {
        ProductVariant variant = createVariant(1L, 256, 12, "Black");
        mockActiveVariant(variant);

        RawOffer rawOffer = createOffer(
                "S26-NO-COLOR",
                "Samsung Galaxy S26 256GB 12GB RAM"
        );

        int result = service.saveOffersForVariant(
                4L, "priceoye", 1L, List.of(rawOffer)
        );

        assertEquals(0, result);
        verify(productOfferRepository, never()).saveAndFlush(any());
    }

    @Test
    void shouldRejectOfferWhenMultipleVariantsMatch() {
        ProductVariant first = createVariant(1L, 256, 12, "Black");
        ProductVariant second = createVariant(2L, 256, 12, "Black");

        mockActiveVariant(first, second);

        RawOffer rawOffer = createOffer(
                "S26-AMBIGUOUS",
                "Samsung Galaxy S26 256GB 12GB RAM Black"
        );

        int result = service.saveOffersForVariant(
                4L, "priceoye", 1L, List.of(rawOffer)
        );

        assertEquals(0, result);
        verify(productOfferRepository, never()).saveAndFlush(any());
    }

    @Test
    void shouldNotOverwriteOfferBelongingToAnotherVariant() {
        ProductVariant selected = createVariant(1L, 256, 12, "Black");
        mockActiveVariant(selected);

        ProductOffer existingOffer = new ProductOffer(
                4L,
                2L,
                "S26-EXISTING",
                "Samsung Galaxy S26 256GB 12GB RAM Black",
                "Seller",
                "https://example.com/product",
                new BigDecimal("240000"),
                BigDecimal.ZERO,
                "PKR",
                "IN_STOCK"
        );

        existingOffer.setVariantId(2L);

        when(productOfferRepository.findByStoreIdAndExternalListingId(
                2L, "S26-EXISTING"
        )).thenReturn(Optional.of(existingOffer));

        RawOffer rawOffer = createOffer(
                "S26-EXISTING",
                "Samsung Galaxy S26 256GB 12GB RAM Black"
        );

        int result = service.saveOffersForVariant(
                4L, "priceoye", 1L, List.of(rawOffer)
        );

        assertEquals(0, result);
        assertEquals(2L, existingOffer.getVariantId());

        verify(productOfferRepository, never()).saveAndFlush(any());
        verify(priceHistoryRepository, never()).save(any());
    }

    // Regression test: general refresh must preserve an existing variant ID.
    @Test
    void shouldPreserveExistingVariantWhenGeneralRefreshCannotIdentifyVariant() {
        ProductOffer existingOffer = new ProductOffer(
                4L,
                2L,
                "S26-EXISTING",
                "Samsung Galaxy S26 256GB 12GB RAM Black",
                "Seller",
                "https://example.com/product",
                new BigDecimal("240000"),
                BigDecimal.ZERO,
                "PKR",
                "IN_STOCK"
        );

        existingOffer.setVariantId(1L);

        when(productOfferRepository.findByStoreIdAndExternalListingId(
                2L, "S26-EXISTING"
        )).thenReturn(Optional.of(existingOffer));

        // Insufficient variant information in the refreshed title.
        RawOffer rawOffer = createOffer(
                "S26-EXISTING",
                "Samsung Galaxy S26"
        );

        int result = service.saveOffers(
                4L,
                "priceoye",
                List.of(rawOffer)
        );

        assertEquals(1, result);
        assertEquals(1L, existingOffer.getVariantId());

        verify(productOfferRepository).saveAndFlush(existingOffer);
    }

    @Test
    void shouldReturn404WhenSelectedVariantDoesNotExist() {
        when(productVariantRepository.findByIdAndProductIdAndStatus(
                999L, 4L, "ACTIVE"
        )).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.saveOffersForVariant(
                        4L,
                        "priceoye",
                        999L,
                        List.of(createOffer("INVALID", "Samsung Galaxy S26 256GB"))
                )
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(productOfferRepository, never()).saveAndFlush(any());
    }

    @Test
    void shouldRejectNullVariantId() {
        assertThrows(
                IllegalArgumentException.class,
                () -> service.saveOffersForVariant(
                        4L,
                        "priceoye",
                        null,
                        List.of(createOffer("NULL-VARIANT", "Samsung Galaxy S26 256GB"))
                )
        );
    }

    @Test
    void shouldReturnZeroWhenOfferListIsEmpty() {
        int result = service.saveOffersForVariant(
                4L, "priceoye", 1L, List.of()
        );

        assertEquals(0, result);
        verify(productRepository, never()).findByIdAndStatus(anyLong(), anyString());
        verify(productOfferRepository, never()).saveAndFlush(any());
    }

    private void mockActiveVariant(ProductVariant... variants) {
        List<ProductVariant> activeVariants = List.of(variants);

        lenient().when(productVariantRepository.findByIdAndProductIdAndStatus(
                variants[0].getId(), 4L, "ACTIVE"
        )).thenReturn(Optional.of(variants[0]));

        lenient().when(productVariantRepository
                .findAllByProductIdAndStatusOrderByStorageGbAsc(4L, "ACTIVE"))
                .thenReturn(activeVariants);
    }

    private ProductVariant createVariant(
            Long id,
            Integer storage,
            Integer ram,
            String color
    ) {
        ProductVariant variant = mock(ProductVariant.class);

        lenient().when(variant.getId()).thenReturn(id);
        lenient().when(variant.getProductId()).thenReturn(4L);
        lenient().when(variant.getStorageGb()).thenReturn(storage);
        lenient().when(variant.getRamGb()).thenReturn(ram);
        lenient().when(variant.getColor()).thenReturn(color);

        return variant;
    }

    private RawOffer createOffer(String externalId, String title) {
        return new RawOffer(
                externalId,
                title,
                "Test Seller",
                "https://example.com/" + externalId,
                new BigDecimal("240000"),
                new BigDecimal("250"),
                "PKR",
                "IN_STOCK"
        );
    }
}
