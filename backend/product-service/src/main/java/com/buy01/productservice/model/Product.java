package com.buy01.productservice.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "products")
public class Product {

    @Id
    private String id;

    private String name;

    private String description;

    private double price;

    private int quantity;

    private String sellerId;

    @Builder.Default
    private List<String> imageUrls = new ArrayList<>();

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
