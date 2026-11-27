package com.buy01.productservice.controller;

import com.buy01.productservice.dto.ProductRequest;
import com.buy01.productservice.dto.ProductResponse;
import com.buy01.productservice.service.ProductService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ProductController.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("ProductController Unit Tests")
class ProductControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private ProductService productService;

    @Test
    @DisplayName("GET /products should return list of products")
    void testListProducts() throws Exception {
        ProductResponse p = ProductResponse.builder()
                .id("p1")
                .name("Laptop")
                .price(999.99)
                .quantity(5)
                .sellerId("seller1")
                .imageUrls(new ArrayList<>())
                .createdAt(LocalDateTime.now().toString())
                .updatedAt(LocalDateTime.now().toString())
                .build();

        when(productService.getAllProducts()).thenReturn(List.of(p));

        mockMvc.perform(get("/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Laptop"))
                .andExpect(jsonPath("$[0].price").value(999.99));
    }

    @Test
    @DisplayName("GET /products/{id} should return product details")
    void testGetProductById() throws Exception {
        ProductResponse p = ProductResponse.builder()
                .id("p1")
                .name("Laptop")
                .price(999.99)
                .sellerId("seller1")
                .imageUrls(new ArrayList<>())
                .build();

        when(productService.getProductById("p1")).thenReturn(p);

        mockMvc.perform(get("/products/p1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("p1"))
                .andExpect(jsonPath("$.name").value("Laptop"));
    }

    @Test
    @DisplayName("POST /products should create product when seller authenticated")
    void testCreateProductAsSeller() throws Exception {
        ProductRequest req = new ProductRequest();
        req.setName("Headphones");
        req.setDescription("Noise cancelling");
        req.setPrice(199.99);
        req.setQuantity(50);

        ProductResponse resp = ProductResponse.builder()
                .id("p2")
                .name("Headphones")
                .price(199.99)
                .sellerId("seller1")
                .imageUrls(new ArrayList<>())
                .build();

        when(productService.createProduct(any(ProductRequest.class), eq("seller1"))).thenReturn(resp);

        mockMvc.perform(post("/products")
                .contentType(MediaType.APPLICATION_JSON)
                .header("X-User-Id", "seller1")
                .header("X-User-Role", "SELLER")
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("p2"))
                .andExpect(jsonPath("$.name").value("Headphones"));
    }

    @Test
    @DisplayName("POST /products should return 401 when not authenticated")
    void testCreateProductUnauthenticated() throws Exception {
        ProductRequest req = new ProductRequest();
        req.setName("Headphones");
        req.setDescription("Noise cancelling");
        req.setPrice(199.99);
        req.setQuantity(50);

        mockMvc.perform(post("/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /products should return 403 when role is CLIENT")
    void testCreateProductForbiddenForClient() throws Exception {
        ProductRequest req = new ProductRequest();
        req.setName("Headphones");
        req.setDescription("Noise cancelling");
        req.setPrice(199.99);
        req.setQuantity(50);

        mockMvc.perform(post("/products")
                .contentType(MediaType.APPLICATION_JSON)
                .header("X-User-Id", "client1")
                .header("X-User-Role", "CLIENT")
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());
    }
}

