package com.buy01.mediaservice.controller;

import com.buy01.mediaservice.dto.MediaResponse;
import com.buy01.mediaservice.exception.MediaOwnershipException;
import com.buy01.mediaservice.model.Media;
import com.buy01.mediaservice.service.MediaService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/media")
@RequiredArgsConstructor
public class MediaController {

    private final MediaService mediaService;

    // ─── Image Upload (Sellers only) ─────────────────────────────────────────────

    @PostMapping("/images")
    public ResponseEntity<MediaResponse> uploadImage(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "productId", required = false) String productId,
            @RequestHeader(value = "X-User-Id", required = false) String sellerId,
            @RequestHeader(value = "X-User-Role", required = false) String role) throws IOException {

        requireSeller(sellerId, role);
        MediaResponse result = mediaService.storeImage(file, sellerId, productId);
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    // ─── Image Serving (Public, with caching) ────────────────────────────────────

    @GetMapping("/images/{id}")
    public ResponseEntity<byte[]> serveImage(@PathVariable String id) throws IOException {
        Media media  = mediaService.findMediaById(id);
        byte[] bytes = mediaService.fetchImageBytes(id);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(media.getContentType()));
        headers.setContentLength(bytes.length);
        headers.setCacheControl(
                CacheControl.maxAge(7, TimeUnit.DAYS).cachePublic().getHeaderValue()
        );

        return new ResponseEntity<>(bytes, headers, HttpStatus.OK);
    }

    // ─── Image Metadata ───────────────────────────────────────────────────────────

    @GetMapping("/images/{id}/info")
    public ResponseEntity<MediaResponse> getImageMetadata(@PathVariable String id) {
        Media media = mediaService.findMediaById(id);
        return ResponseEntity.ok(buildResponse(media));
    }

    // ─── Images by Product / Seller (Public) ──────────────────────────────────────

    @GetMapping("/images/product/{productId}")
    public ResponseEntity<List<MediaResponse>> imagesByProduct(@PathVariable String productId) {
        return ResponseEntity.ok(mediaService.listByProduct(productId));
    }

    @GetMapping("/images/seller/{sellerId}")
    public ResponseEntity<List<MediaResponse>> imagesBySeller(@PathVariable String sellerId) {
        return ResponseEntity.ok(mediaService.listBySeller(sellerId));
    }

    // ─── Image Deletion (Sellers only, ownership enforced in service) ─────────────

    @DeleteMapping("/images/{id}")
    public ResponseEntity<Map<String, String>> removeImage(
            @PathVariable String id,
            @RequestHeader(value = "X-User-Id", required = false) String sellerId,
            @RequestHeader(value = "X-User-Role", required = false) String role) throws IOException {

        requireSeller(sellerId, role);
        mediaService.removeImage(id, sellerId);
        return ResponseEntity.ok(Map.of("message", "Image removed successfully"));
    }

    // ─── Private Guards ───────────────────────────────────────────────────────────

    private void requireSeller(String sellerId, String role) {
        if (sellerId == null || sellerId.isBlank()) {
            throw new com.buy01.mediaservice.exception.FileValidationException("Authentication required");
        }
        if (!"SELLER".equals(role)) {
            throw new MediaOwnershipException("Only sellers are permitted to perform this action");
        }
    }

    private MediaResponse buildResponse(Media media) {
        return MediaResponse.builder()
                .id(media.getId())
                .filename(media.getFilename())
                .originalFilename(media.getOriginalFilename())
                .contentType(media.getContentType())
                .size(media.getSize())
                .sellerId(media.getSellerId())
                .productId(media.getProductId())
                .url("/media/images/" + media.getId())
                .createdAt(media.getCreatedAt() != null ? media.getCreatedAt().toString() : null)
                .build();
    }
}
