package com.buy01.mediaservice.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class MediaNotFoundException extends RuntimeException {

    public MediaNotFoundException(String mediaId) {
        super("Media asset with id '" + mediaId + "' was not found");
    }
}
