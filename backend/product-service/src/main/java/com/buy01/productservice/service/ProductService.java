package com.buy01.productservice.service;

import com.buy01.productservice.dto.ProductRequest;
import com.buy01.productservice.dto.ProductResponse;
import com.buy01.productservice.exception.OwnershipViolationException;
import com.buy01.productservice.exception.ProductNotFoundException;
import com.buy01.productservice.model.Product;
import com.buy01.productservice.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    public List<ProductResponse> getAllProducts() {
        return productRepository.findAll().stream()
                .map(this::toProductResponse)
                .collect(Collectors.toList());
    }

    public ProductResponse getProductById(String id) {
        return toProductResponse(fetchProduct(id));
    }

    public List<ProductResponse> getProductsBySeller(String sellerId) {
        return productRepository.findBySellerId(sellerId).stream()
                .map(this::toProductResponse)
                .collect(Collectors.toList());
    }

    public ProductResponse createProduct(ProductRequest request, String sellerId) {
        Product product = Product.builder()
                .name(request.getName())
                .description(request.getDescription())
                .price(request.getPrice())
                .quantity(request.getQuantity())
                .sellerId(sellerId)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        Product saved = productRepository.save(product);
        publishProductCreatedEvent(saved, sellerId);
        return toProductResponse(saved);
    }

    public ProductResponse updateProduct(String id, ProductRequest request, String sellerId) {
        Product product = fetchProduct(id);
        verifySellerOwnership(product, sellerId, "modify");

        product.setName(request.getName());
        product.setDescription(request.getDescription());
        product.setPrice(request.getPrice());
        product.setQuantity(request.getQuantity());
        product.setUpdatedAt(LocalDateTime.now());

        return toProductResponse(productRepository.save(product));
    }

    public void deleteProduct(String id, String sellerId) {
        Product product = fetchProduct(id);
        verifySellerOwnership(product, sellerId, "delete");
        productRepository.deleteById(id);
    }

    public ProductResponse addImageUrl(String productId, String imageUrl, String sellerId) {
        Product product = fetchProduct(productId);
        verifySellerOwnership(product, sellerId, "modify images for");
        product.getImageUrls().add(imageUrl);
        product.setUpdatedAt(LocalDateTime.now());
        return toProductResponse(productRepository.save(product));
    }

    public ProductResponse removeImageUrl(String productId, String imageUrl, String sellerId) {
        Product product = fetchProduct(productId);
        verifySellerOwnership(product, sellerId, "modify images for");
        product.getImageUrls().remove(imageUrl);
        product.setUpdatedAt(LocalDateTime.now());
        return toProductResponse(productRepository.save(product));
    }

    // ─── Private Helpers ────────────────────────────────────────────────────────

    private Product fetchProduct(String id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
    }

    private void verifySellerOwnership(Product product, String sellerId, String action) {
        if (!product.getSellerId().equals(sellerId)) {
            throw new OwnershipViolationException(
                    "You are not authorized to " + action + " this product"
            );
        }
    }

    private void publishProductCreatedEvent(Product product, String sellerId) {
        try {
            String payload = String.format(
                    "{\"productId\":\"%s\",\"sellerId\":\"%s\",\"name\":\"%s\"}",
                    product.getId(), sellerId, product.getName()
            );
            kafkaTemplate.send("product-created", product.getId(), payload);
        } catch (Exception e) {
            log.warn("Kafka event skipped: {}", e.getMessage());
        }
    }

    private ProductResponse toProductResponse(Product product) {
        return ProductResponse.builder()
                .id(product.getId())
                .name(product.getName())
                .description(product.getDescription())
                .price(product.getPrice())
                .quantity(product.getQuantity())
                .sellerId(product.getSellerId())
                .imageUrls(product.getImageUrls())
                .createdAt(product.getCreatedAt() != null ? product.getCreatedAt().toString() : null)
                .updatedAt(product.getUpdatedAt() != null ? product.getUpdatedAt().toString() : null)
                .build();
    }
}
