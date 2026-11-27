package com.buy01.productservice.service;

import com.buy01.productservice.dto.ProductRequest;
import com.buy01.productservice.dto.ProductResponse;
import com.buy01.productservice.exception.OwnershipViolationException;
import com.buy01.productservice.exception.ProductNotFoundException;
import com.buy01.productservice.model.Product;
import com.buy01.productservice.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ProductService Unit Tests")
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    @InjectMocks
    private ProductService productService;

    private Product sampleProduct;

    @BeforeEach
    void setUp() {
        sampleProduct = Product.builder()
                .id("p1")
                .name("Keyboard")
                .description("Mechanical keyboard")
                .price(99.99)
                .quantity(10)
                .sellerId("seller1")
                .imageUrls(new ArrayList<>())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("Should return all products")
    void testGetAllProducts() {
        when(productRepository.findAll()).thenReturn(List.of(sampleProduct));

        List<ProductResponse> products = productService.getAllProducts();

        assertEquals(1, products.size());
        assertEquals("Keyboard", products.get(0).getName());
    }

    @Test
    @DisplayName("Should return product by ID")
    void testGetProductById() {
        when(productRepository.findById("p1")).thenReturn(Optional.of(sampleProduct));

        ProductResponse response = productService.getProductById("p1");

        assertNotNull(response);
        assertEquals("p1", response.getId());
        assertEquals(99.99, response.getPrice());
    }

    @Test
    @DisplayName("Should throw ProductNotFoundException for missing product")
    void testGetProductNotFound() {
        when(productRepository.findById("p999")).thenReturn(Optional.empty());

        assertThrows(ProductNotFoundException.class, () -> productService.getProductById("p999"));
    }

    @Test
    @DisplayName("Should create product successfully")
    void testCreateProduct() {
        ProductRequest req = new ProductRequest();
        req.setName("Mouse");
        req.setDescription("Gaming mouse");
        req.setPrice(49.99);
        req.setQuantity(20);

        when(productRepository.save(any(Product.class))).thenReturn(sampleProduct);

        ProductResponse response = productService.createProduct(req, "seller1");

        assertNotNull(response);
        verify(productRepository, times(1)).save(any(Product.class));
    }

    @Test
    @DisplayName("Should update product when seller is the owner")
    void testUpdateProductSuccess() {
        ProductRequest updateReq = new ProductRequest();
        updateReq.setName("Updated Keyboard");
        updateReq.setDescription("New description");
        updateReq.setPrice(129.99);
        updateReq.setQuantity(15);

        when(productRepository.findById("p1")).thenReturn(Optional.of(sampleProduct));
        when(productRepository.save(any(Product.class))).thenReturn(sampleProduct);

        ProductResponse response = productService.updateProduct("p1", updateReq, "seller1");

        assertNotNull(response);
        verify(productRepository, times(1)).save(any(Product.class));
    }

    @Test
    @DisplayName("Should reject update when requester is not the seller owner")
    void testUpdateProductForbiddenForNonOwner() {
        ProductRequest updateReq = new ProductRequest();
        updateReq.setName("Hacked Name");

        when(productRepository.findById("p1")).thenReturn(Optional.of(sampleProduct));

        assertThrows(OwnershipViolationException.class, () ->
                productService.updateProduct("p1", updateReq, "another_seller"));
        verify(productRepository, never()).save(any(Product.class));
    }

    @Test
    @DisplayName("Should delete product when seller is the owner")
    void testDeleteProductSuccess() {
        when(productRepository.findById("p1")).thenReturn(Optional.of(sampleProduct));

        productService.deleteProduct("p1", "seller1");

        verify(productRepository, times(1)).deleteById("p1");
    }

    @Test
    @DisplayName("Should reject delete when requester is not the seller owner")
    void testDeleteProductForbiddenForNonOwner() {
        when(productRepository.findById("p1")).thenReturn(Optional.of(sampleProduct));

        assertThrows(OwnershipViolationException.class, () ->
                productService.deleteProduct("p1", "different_seller"));
        verify(productRepository, never()).deleteById(anyString());
    }

    @Test
    @DisplayName("Should link image to product")
    void testAddImageUrl() {
        when(productRepository.findById("p1")).thenReturn(Optional.of(sampleProduct));
        when(productRepository.save(any(Product.class))).thenReturn(sampleProduct);

        ProductResponse response = productService.addImageUrl("p1", "img-123", "seller1");

        assertNotNull(response);
        verify(productRepository, times(1)).save(any(Product.class));
    }
}

