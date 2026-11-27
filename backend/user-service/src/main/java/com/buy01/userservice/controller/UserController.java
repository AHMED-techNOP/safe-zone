package com.buy01.userservice.controller;

import com.buy01.userservice.dto.*;
import com.buy01.userservice.exception.AccessForbiddenException;
import com.buy01.userservice.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    // ─── Auth Endpoints ──────────────────────────────────────────────────────────

    @PostMapping("/auth/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        AuthResponse response = userService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/auth/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(userService.login(request));
    }

    // ─── Profile Endpoints ───────────────────────────────────────────────────────

    @GetMapping("/me")
    public ResponseEntity<UserResponse> getProfile(
            @RequestHeader(value = "X-User-Id", required = false) String callerId) {
        requireAuthentication(callerId);
        return ResponseEntity.ok(userService.getProfile(callerId));
    }

    @PutMapping("/me")
    public ResponseEntity<UserResponse> updateProfile(
            @RequestHeader(value = "X-User-Id", required = false) String callerId,
            @Valid @RequestBody UpdateProfileRequest request) {
        requireAuthentication(callerId);
        return ResponseEntity.ok(userService.updateProfile(callerId, request));
    }

    // ─── User Management Endpoints ───────────────────────────────────────────────

    @GetMapping("/users")
    public ResponseEntity<List<UserResponse>> listAllUsers() {
        return ResponseEntity.ok(userService.getAllUsers());
    }

    @GetMapping("/users/{id}")
    public ResponseEntity<UserResponse> findUserById(@PathVariable String id) {
        return ResponseEntity.ok(userService.getUserById(id));
    }

    @DeleteMapping("/users/{id}")
    public ResponseEntity<Map<String, String>> removeUser(
            @PathVariable String id,
            @RequestHeader(value = "X-User-Id", required = false) String callerId) {
        if (callerId == null || !callerId.equals(id)) {
            throw new AccessForbiddenException("You are not authorized to delete this account");
        }
        userService.deleteUser(id);
        return ResponseEntity.ok(Map.of("message", "Account removed successfully"));
    }

    // ─── Private Guards ───────────────────────────────────────────────────────────

    private void requireAuthentication(String callerId) {
        if (callerId == null || callerId.isBlank()) {
            throw new com.buy01.userservice.exception.AuthenticationFailedException("Authentication required");
        }
    }
}
