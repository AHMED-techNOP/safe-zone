package com.buy01.mediaservice.util;

import com.buy01.mediaservice.exception.FileValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("FileStorageHelper Tests")
class FileStorageHelperTest {

    // Valid JPEG header bytes: FF D8 FF E0
    private static final byte[] VALID_JPEG_BYTES = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10};
    // Valid PNG header bytes: 89 50 4E 47 0D 0A 1A 0A
    private static final byte[] VALID_PNG_BYTES = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};

    @Test
    @DisplayName("Should accept valid JPEG image")
    void testValidJpeg() throws IOException {
        MockMultipartFile file = new MockMultipartFile(
                "file", "photo.jpg", "image/jpeg", VALID_JPEG_BYTES);

        assertDoesNotThrow(() -> FileStorageHelper.validateImageFile(file));
    }

    @Test
    @DisplayName("Should accept valid PNG image")
    void testValidPng() throws IOException {
        MockMultipartFile file = new MockMultipartFile(
                "file", "icon.png", "image/png", VALID_PNG_BYTES);

        assertDoesNotThrow(() -> FileStorageHelper.validateImageFile(file));
    }

    @Test
    @DisplayName("Should reject file exceeding 2MB limit")
    void testFileTooLarge() {
        byte[] largeBytes = new byte[3 * 1024 * 1024]; // 3 MB
        MockMultipartFile file = new MockMultipartFile(
                "file", "large.jpg", "image/jpeg", largeBytes);

        FileValidationException ex = assertThrows(FileValidationException.class, () ->
                FileStorageHelper.validateImageFile(file));
        assertTrue(ex.getMessage().contains("exceeds the 2 MB limit"));
    }

    @Test
    @DisplayName("Should reject non-image MIME type")
    void testNonImageMimeType() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "document.pdf", "application/pdf", new byte[]{0x25, 0x50, 0x44, 0x46});

        assertThrows(FileValidationException.class, () ->
                FileStorageHelper.validateImageFile(file));
    }

    @Test
    @DisplayName("Should reject empty file")
    void testEmptyFile() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "empty.jpg", "image/jpeg", new byte[0]);

        assertThrows(FileValidationException.class, () ->
                FileStorageHelper.validateImageFile(file));
    }

    @Test
    @DisplayName("Should reject image when content does not match MIME type (content spoofing)")
    void testSpoofedMimeType() {
        // Plain text content declared as image/jpeg
        byte[] textBytes = "This is a text file not a JPEG".getBytes();
        MockMultipartFile file = new MockMultipartFile(
                "file", "fake.jpg", "image/jpeg", textBytes);

        FileValidationException ex = assertThrows(FileValidationException.class, () ->
                FileStorageHelper.validateImageFile(file));
        assertTrue(ex.getMessage().contains("File content does not match its declared MIME type"));
    }

    @Test
    @DisplayName("Should sanitize filename to prevent directory traversal")
    void testSanitizeFilename() {
        String clean = FileStorageHelper.sanitize("../../secret.jpg");
        assertFalse(clean.contains(".."));
        assertFalse(clean.contains("/"));
        assertTrue(clean.contains("secret.jpg"));
    }

    @Test
    @DisplayName("Should generate unique storage name with original extension")
    void testGenerateStorageName() {
        String storageName = FileStorageHelper.generateStorageName("photo.png");
        assertTrue(storageName.endsWith(".png"));
        assertNotEquals("photo.png", storageName);
    }
}

