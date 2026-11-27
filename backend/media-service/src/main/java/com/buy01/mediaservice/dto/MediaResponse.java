package com.buy01.mediaservice.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MediaResponse {
    private String id;
    private String filename;
    private String originalFilename;
    private String contentType;
    private long size;
    private String sellerId;
    private String productId;
    private String url;
    private String createdAt;
}
