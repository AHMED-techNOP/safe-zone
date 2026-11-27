package com.buy01.mediaservice.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.FORBIDDEN)
public class MediaOwnershipException extends RuntimeException {

    public MediaOwnershipException(String message) {
        super(message);
    }
}
