package com.buy01.mediaservice.service;

import com.buy01.mediaservice.dto.MediaResponse;
import com.buy01.mediaservice.exception.MediaNotFoundException;
import com.buy01.mediaservice.exception.MediaOwnershipException;
import com.buy01.mediaservice.model.Media;
import com.buy01.mediaservice.repository.MediaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("MediaService Unit Tests")
class MediaServiceTest {

    @Mock
    private MediaRepository mediaRepository;

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    @InjectMocks
    private MediaService mediaService;

    private Media sampleMedia;
    private Path tempDir;

    // Valid JPEG header bytes: FF D8 FF E0
    private static final byte[] VALID_JPEG = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10};

    @BeforeEach
    void setUp() throws IOException {
        tempDir = Files.createTempDirectory("media-test");
        ReflectionTestUtils.setField(mediaService, "uploadDirectory", tempDir.toString());

        sampleMedia = Media.builder()
                .id("m1")
                .filename("uuid-name.jpg")
                .originalFilename("photo.jpg")
                .contentType("image/jpeg")
                .size(1024L)
                .sellerId("seller1")
                .productId("p1")
                .filePath(tempDir.resolve("uuid-name.jpg").toString())
                .createdAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("Should successfully store valid image file")
    void testStoreImageSuccess() throws IOException {
        MockMultipartFile file = new MockMultipartFile(
                "file", "photo.jpg", "image/jpeg", VALID_JPEG);

        when(mediaRepository.save(any(Media.class))).thenReturn(sampleMedia);

        MediaResponse resp = mediaService.storeImage(file, "seller1", "p1");

        assertNotNull(resp);
        assertEquals("m1", resp.getId());
        assertEquals("photo.jpg", resp.getOriginalFilename());
        verify(mediaRepository, times(1)).save(any(Media.class));
    }

    @Test
    @DisplayName("Should find media by ID")
    void testFindMediaByIdSuccess() {
        when(mediaRepository.findById("m1")).thenReturn(Optional.of(sampleMedia));

        Media media = mediaService.findMediaById("m1");

        assertNotNull(media);
        assertEquals("m1", media.getId());
        assertEquals("seller1", media.getSellerId());
    }

    @Test
    @DisplayName("Should throw MediaNotFoundException for non-existent ID")
    void testFindMediaByIdNotFound() {
        when(mediaRepository.findById("non-existent")).thenReturn(Optional.empty());

        assertThrows(MediaNotFoundException.class, () -> mediaService.findMediaById("non-existent"));
    }

    @Test
    @DisplayName("Should list media by seller ID")
    void testListBySeller() {
        when(mediaRepository.findBySellerId("seller1")).thenReturn(List.of(sampleMedia));

        List<MediaResponse> list = mediaService.listBySeller("seller1");

        assertEquals(1, list.size());
        assertEquals("photo.jpg", list.get(0).getOriginalFilename());
    }

    @Test
    @DisplayName("Should delete media when requesting seller is owner")
    void testRemoveImageSuccess() throws IOException {
        // Create actual temp file on disk so removeFile doesn't fail
        File createdFile = tempDir.resolve("uuid-name.jpg").toFile();
        createdFile.createNewFile();

        when(mediaRepository.findById("m1")).thenReturn(Optional.of(sampleMedia));

        mediaService.removeImage("m1", "seller1");

        verify(mediaRepository, times(1)).deleteById("m1");
    }

    @Test
    @DisplayName("Should reject media deletion when requester is not the seller owner")
    void testRemoveImageForbiddenForNonOwner() {
        when(mediaRepository.findById("m1")).thenReturn(Optional.of(sampleMedia));

        assertThrows(MediaOwnershipException.class, () ->
                mediaService.removeImage("m1", "different_seller"));
        verify(mediaRepository, never()).deleteById(anyString());
    }
}

