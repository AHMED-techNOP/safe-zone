package com.buy01.mediaservice.util;

import com.buy01.mediaservice.exception.FileValidationException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * Utility class for file storage operations and image content validation.
 * Handles disk persistence, path resolution, and magic-byte sniffing.
 */
public final class FileStorageHelper {

    private static final long MAX_BYTES = 2 * 1024 * 1024; // 2 MB

    private static final List<String> PERMITTED_CONTENT_TYPES = Arrays.asList(
            "image/jpeg", "image/png", "image/gif", "image/webp", "image/svg+xml", "image/bmp"
    );

    private static final byte[] SIG_JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] SIG_PNG  = {(byte) 0x89, 0x50, 0x4E, 0x47};
    private static final byte[] SIG_GIF87 = "GIF87a".getBytes();
    private static final byte[] SIG_GIF89 = "GIF89a".getBytes();

    private FileStorageHelper() {}

    /**
     * Validates that the uploaded file meets MIME type and size requirements,
     * then verifies the file content via magic-byte inspection.
     */
    public static void validateImageFile(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new FileValidationException("No file was provided or the file is empty");
        }

        if (file.getSize() > MAX_BYTES) {
            throw new FileValidationException(
                    String.format("File size %d bytes exceeds the 2 MB limit", file.getSize()));
        }

        String contentType = file.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            throw new FileValidationException("Only image files are accepted");
        }

        if (!PERMITTED_CONTENT_TYPES.contains(contentType)) {
            throw new FileValidationException(
                    "Unsupported image format. Supported: JPEG, PNG, GIF, WebP, SVG, BMP");
        }

        byte[] rawBytes = file.getBytes();
        if (!isContentConsistentWithType(rawBytes, contentType)) {
            throw new FileValidationException(
                    "File content does not match its declared MIME type. Possible malicious upload rejected.");
        }
    }

    /**
     * Stores the file on disk under the given directory, returning the saved Path.
     */
    public static Path storeFile(MultipartFile file, String uploadDir, String filename) throws IOException {
        Path directory = Paths.get(uploadDir);
        if (!Files.exists(directory)) {
            Files.createDirectories(directory);
        }

        Path destination = directory.resolve(filename);
        try (InputStream stream = file.getInputStream()) {
            Files.copy(stream, destination, StandardCopyOption.REPLACE_EXISTING);
        }
        return destination;
    }

    /**
     * Deletes a file if it exists; silently skips if already absent.
     */
    public static void removeFile(String filePath) throws IOException {
        if (filePath == null) return;
        Path path = Paths.get(filePath);
        Files.deleteIfExists(path);
    }

    /**
     * Generates a unique filename preserving the original extension.
     */
    public static String generateStorageName(String originalFilename) {
        String extension = extractExtension(originalFilename);
        return UUID.randomUUID() + "." + extension;
    }

    /**
     * Strips directory traversal characters from the original filename.
     */
    public static String sanitize(String filename) {
        if (filename == null) return "upload";
        return filename.replaceAll("[/\\\\]", "_").replaceAll("\\.\\.", "_");
    }

    // ─── Private Helpers ────────────────────────────────────────────────────────

    private static boolean isContentConsistentWithType(byte[] data, String contentType) {
        if (data.length < 4) return false;

        return switch (contentType) {
            case "image/jpeg"   -> startsWith(data, SIG_JPEG);
            case "image/png"    -> startsWith(data, SIG_PNG);
            case "image/gif"    -> startsWith(data, SIG_GIF87) || startsWith(data, SIG_GIF89);
            case "image/webp"   -> data.length >= 12 && data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F';
            case "image/bmp"    -> data[0] == 'B' && data[1] == 'M';
            case "image/svg+xml" -> {
                String preview = new String(data, 0, Math.min(data.length, 500));
                yield preview.contains("<svg") || preview.contains("<?xml");
            }
            default -> false;
        };
    }

    private static boolean startsWith(byte[] data, byte[] signature) {
        if (data.length < signature.length) return false;
        for (int i = 0; i < signature.length; i++) {
            if (data[i] != signature[i]) return false;
        }
        return true;
    }

    private static String extractExtension(String filename) {
        if (filename == null) return "jpg";
        int lastDot = filename.lastIndexOf('.');
        if (lastDot > 0 && lastDot < filename.length() - 1) {
            return filename.substring(lastDot + 1).toLowerCase();
        }
        return "jpg";
    }
}
