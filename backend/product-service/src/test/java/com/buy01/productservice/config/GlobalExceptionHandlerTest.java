package com.buy01.productservice.config;

import com.buy01.productservice.exception.NotAuthenticatedException;
import com.buy01.productservice.exception.OwnershipViolationException;
import com.buy01.productservice.exception.ProductNotFoundException;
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
        BeanPropertyBindingResult result = new BeanPropertyBindingResult(new Object(), "product");
        result.addError(new FieldError("product", "name", "must not be blank"));
        Method method = this.getClass().getDeclaredMethod("handlesValidationErrors");
        MethodArgumentNotValidException ex = new MethodArgumentNotValidException(
                new MethodParameter(method, -1), result);

        ResponseEntity<Map<String, Object>> response = handler.handleValidationErrors(ex);
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("Request validation failed", response.getBody().get("error"));
    }

    @Test
    void handlesProductExceptions() {
        assertEquals(HttpStatus.NOT_FOUND,
                handler.handleProductNotFound(new ProductNotFoundException("p1")).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN,
                handler.handleOwnershipViolation(new OwnershipViolationException("denied")).getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED,
                handler.handleNotAuthenticated(new NotAuthenticatedException("unauth")).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST,
                handler.handleBadRequest(new IllegalArgumentException("bad")).getStatusCode());
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR,
                handler.handleUnexpected(new RuntimeException("boom")).getStatusCode());
    }
}

