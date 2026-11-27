package com.buy01.mediaservice.service;

import com.buy01.mediaservice.dto.MediaResponse;
import com.buy01.mediaservice.exception.MediaNotFoundException;
import com.buy01.mediaservice.exception.MediaOwnershipException;
import com.buy01.mediaservice.model.Media;
import com.buy01.mediaservice.repository.MediaRepository;
import com.buy01.mediaservice.util.FileStorageHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class MediaService {

    private final MediaRepository mediaRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    @Value("${media.upload.dir}")
    private String uploadDirectory;

    public MediaResponse storeImage(MultipartFile file, String sellerId, String productId) throws IOException {
        FileStorageHelper.validateImageFile(file);

        String originalName = FileStorageHelper.sanitize(file.getOriginalFilename());
        String storageName  = FileStorageHelper.generateStorageName(originalName);

        Path savedPath = FileStorageHelper.storeFile(file, uploadDirectory, storageName);

        Media media = Media.builder()
                .filename(storageName)
                .originalFilename(originalName)
                .contentType(file.getContentType())
                .size(file.getSize())
                .sellerId(sellerId)
                .productId(productId)
                .filePath(savedPath.toString())
                .createdAt(LocalDateTime.now())
                .build();

        Media persisted = mediaRepository.save(media);
        publishImageUploadedEvent(persisted, productId);

        return toMediaResponse(persisted);
    }

    public byte[] fetchImageBytes(String id) throws IOException {
        Media media = findMediaById(id);
        Path filePath = Paths.get(media.getFilePath());

        if (!Files.exists(filePath)) {
            throw new MediaNotFoundException(id);
        }
        return Files.readAllBytes(filePath);
    }

    public Media findMediaById(String id) {
        return mediaRepository.findById(id)
                .orElseThrow(() -> new MediaNotFoundException(id));
    }

    public List<MediaResponse> listByProduct(String productId) {
        return mediaRepository.findByProductId(productId).stream()
                .map(this::toMediaResponse)
                .collect(Collectors.toList());
    }

    public List<MediaResponse> listBySeller(String sellerId) {
        return mediaRepository.findBySellerId(sellerId).stream()
                .map(this::toMediaResponse)
                .collect(Collectors.toList());
    }

    public void removeImage(String id, String requestingSellerId) throws IOException {
        Media media = findMediaById(id);

        if (!media.getSellerId().equals(requestingSellerId)) {
            throw new MediaOwnershipException("You are not authorized to delete this image");
        }

        FileStorageHelper.removeFile(media.getFilePath());
        mediaRepository.deleteById(id);
    }

    // ─── Private Helpers ────────────────────────────────────────────────────────

    private void publishImageUploadedEvent(Media media, String productId) {
        try {
            String payload = String.format(
                    "{\"mediaId\":\"%s\",\"sellerId\":\"%s\",\"productId\":\"%s\"}",
                    media.getId(), media.getSellerId(), productId
            );
            kafkaTemplate.send("image-uploaded", media.getId(), payload);
        } catch (Exception e) {
            log.warn("Kafka upload event skipped: {}", e.getMessage());
        }
    }

    private MediaResponse toMediaResponse(Media media) {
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
