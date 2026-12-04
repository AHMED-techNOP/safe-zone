package com.buy01.userservice.config;

import com.buy01.userservice.exception.AccessForbiddenException;
import com.buy01.userservice.exception.AccountNotFoundException;
import com.buy01.userservice.exception.AuthenticationFailedException;
import com.buy01.userservice.exception.IdentityConflictException;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.lang.reflect.Method;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void handlesValidationErrors() throws NoSuchMethodException {
        BeanPropertyBindingResult result = new BeanPropertyBindingResult(new Object(), "request");
        result.addError(new FieldError("request", "email", "must be valid"));
        Method method = this.getClass().getDeclaredMethod("handlesValidationErrors");
        MethodArgumentNotValidException ex = new MethodArgumentNotValidException(
                new MethodParameter(method, -1), result);

        ResponseEntity<Map<String, Object>> response = handler.handleValidationErrors(ex);
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("Validation failed", response.getBody().get("error"));
    }

    @Test
    void handlesAllDomainExceptions() {
        assertEquals(HttpStatus.NOT_FOUND,
                handler.handleAccountNotFound(new AccountNotFoundException("id", "u1")).getStatusCode());
        assertEquals(HttpStatus.CONFLICT,
                handler.handleIdentityConflict(new IdentityConflictException("exists")).getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED,
                handler.handleAuthFailure(new AuthenticationFailedException("bad creds")).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN,
                handler.handleForbidden(new AccessForbiddenException("forbidden")).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST,
                handler.handleBadRequest(new IllegalArgumentException("bad arg")).getStatusCode());
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR,
                handler.handleUnexpected(new RuntimeException("boom")).getStatusCode());
    }
}

