package com.buy01.productservice.controller;

import com.buy01.productservice.dto.ProductRequest;
import com.buy01.productservice.dto.ProductResponse;
import com.buy01.productservice.exception.NotAuthenticatedException;
import com.buy01.productservice.exception.OwnershipViolationException;
import com.buy01.productservice.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    // ─── Public Endpoints ────────────────────────────────────────────────────────

    @GetMapping
    public ResponseEntity<List<ProductResponse>> listProducts() {
        return ResponseEntity.ok(productService.getAllProducts());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProductResponse> getProduct(@PathVariable String id) {
        return ResponseEntity.ok(productService.getProductById(id));
    }

    @GetMapping("/seller/{sellerId}")
    public ResponseEntity<List<ProductResponse>> getSellerProducts(@PathVariable String sellerId) {
        return ResponseEntity.ok(productService.getProductsBySeller(sellerId));
    }

    // ─── Seller-Only Endpoints ────────────────────────────────────────────────────

    @PostMapping
    public ResponseEntity<ProductResponse> createProduct(
            @Valid @RequestBody ProductRequest request,
            @RequestHeader(value = "X-User-Id", required = false) String sellerId,
            @RequestHeader(value = "X-User-Role", required = false) String role) {

        requireSeller(sellerId, role);
        ProductResponse created = productService.createProduct(request, sellerId);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<ProductResponse> updateProduct(
            @PathVariable String id,
            @Valid @RequestBody ProductRequest request,
            @RequestHeader(value = "X-User-Id", required = false) String sellerId,
            @RequestHeader(value = "X-User-Role", required = false) String role) {

        requireSeller(sellerId, role);
        return ResponseEntity.ok(productService.updateProduct(id, request, sellerId));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> deleteProduct(
            @PathVariable String id,
            @RequestHeader(value = "X-User-Id", required = false) String sellerId,
            @RequestHeader(value = "X-User-Role", required = false) String role) {

        requireSeller(sellerId, role);
        productService.deleteProduct(id, sellerId);
        return ResponseEntity.ok(Map.of("message", "Product deleted successfully"));
    }

    // ─── Image Management ────────────────────────────────────────────────────────

    @PostMapping("/{id}/images")
    public ResponseEntity<ProductResponse> attachImage(
            @PathVariable String id,
            @RequestBody Map<String, String> body,
            @RequestHeader(value = "X-User-Id", required = false) String sellerId,
            @RequestHeader(value = "X-User-Role", required = false) String role) {

        requireSeller(sellerId, role);
        String imageUrl = extractImageUrl(body);
        return ResponseEntity.ok(productService.addImageUrl(id, imageUrl, sellerId));
    }

    @DeleteMapping("/{id}/images")
    public ResponseEntity<ProductResponse> detachImage(
            @PathVariable String id,
            @RequestBody Map<String, String> body,
            @RequestHeader(value = "X-User-Id", required = false) String sellerId,
            @RequestHeader(value = "X-User-Role", required = false) String role) {

        requireSeller(sellerId, role);
        String imageUrl = extractImageUrl(body);
        return ResponseEntity.ok(productService.removeImageUrl(id, imageUrl, sellerId));
    }

    // ─── Private Guards ───────────────────────────────────────────────────────────

    private void requireSeller(String sellerId, String role) {
        if (sellerId == null || sellerId.isBlank()) {
            throw new NotAuthenticatedException("Authentication required to perform this action");
        }
        if (!"SELLER".equals(role)) {
            throw new OwnershipViolationException("Only sellers are permitted to perform this action");
        }
    }

    private String extractImageUrl(Map<String, String> body) {
        String imageUrl = body.get("imageUrl");
        if (imageUrl == null || imageUrl.isBlank()) {
            throw new IllegalArgumentException("imageUrl is required");
        }
        return imageUrl;
    }
}
