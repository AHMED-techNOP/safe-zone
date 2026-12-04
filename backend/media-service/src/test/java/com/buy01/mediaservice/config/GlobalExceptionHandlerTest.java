package com.buy01.mediaservice.config;

import com.buy01.mediaservice.exception.FileValidationException;
import com.buy01.mediaservice.exception.MediaNotFoundException;
import com.buy01.mediaservice.exception.MediaOwnershipException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void handlesAllMediaExceptions() {
        assertEquals(HttpStatus.BAD_REQUEST,
                handler.handleExceededUploadSize(new MaxUploadSizeExceededException(2097152)).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST,
                handler.handleFileValidation(new FileValidationException("invalid file")).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND,
                handler.handleMediaNotFound(new MediaNotFoundException("m1")).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN,
                handler.handleOwnershipViolation(new MediaOwnershipException("not owner")).getStatusCode());
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR,
                handler.handleIoFailure(new IOException("disk full")).getStatusCode());
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR,
                handler.handleUnexpected(new RuntimeException("unexpected")).getStatusCode());
    }
}

