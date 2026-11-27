package com.buy01.userservice.service;

import com.buy01.userservice.dto.*;
import com.buy01.userservice.exception.AccountNotFoundException;
import com.buy01.userservice.exception.AuthenticationFailedException;
import com.buy01.userservice.exception.IdentityConflictException;
import com.buy01.userservice.model.User;
import com.buy01.userservice.repository.UserRepository;
import com.buy01.userservice.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final KafkaTemplate<String, String> kafkaTemplate;

    public AuthResponse register(RegisterRequest request) {
        assertUsernameAvailable(request.getUsername());
        assertEmailAvailable(request.getEmail());

        User newUser = User.builder()
                .username(request.getUsername())
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .name(request.getName())
                .role(request.getRole())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        User savedUser = userRepository.save(newUser);
        publishUserRegisteredEvent(savedUser);

        String token = jwtUtil.generateToken(savedUser.getId(), savedUser.getUsername(), savedUser.getRole().name());
        return buildAuthResponse(savedUser, token);
    }

    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByUsername(request.getUsername())
                .orElseThrow(() -> new AuthenticationFailedException("Invalid username or password"));

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new AuthenticationFailedException("Invalid username or password");
        }

        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), user.getRole().name());
        return buildAuthResponse(user, token);
    }

    public UserResponse getProfile(String userId) {
        return toUserResponse(findAccountById(userId));
    }

    public UserResponse updateProfile(String userId, UpdateProfileRequest request) {
        User user = findAccountById(userId);

        if (request.getUsername() != null && !request.getUsername().equals(user.getUsername())) {
            assertUsernameAvailable(request.getUsername());
            user.setUsername(request.getUsername());
        }

        if (request.getEmail() != null && !request.getEmail().equals(user.getEmail())) {
            assertEmailAvailable(request.getEmail());
            user.setEmail(request.getEmail());
        }

        if (request.getName() != null) {
            user.setName(request.getName());
        }

        if (request.getAvatarUrl() != null) {
            user.setAvatarUrl(request.getAvatarUrl());
        }

        user.setUpdatedAt(LocalDateTime.now());
        return toUserResponse(userRepository.save(user));
    }

    public UserResponse getUserById(String userId) {
        return toUserResponse(findAccountById(userId));
    }

    public List<UserResponse> getAllUsers() {
        return userRepository.findAll().stream()
                .map(this::toUserResponse)
                .collect(Collectors.toList());
    }

    public void deleteUser(String userId) {
        if (!userRepository.existsById(userId)) {
            throw new AccountNotFoundException("id", userId);
        }
        userRepository.deleteById(userId);
    }

    // ─── Private Helpers ────────────────────────────────────────────────────────

    private User findAccountById(String userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new AccountNotFoundException("id", userId));
    }

    private void assertUsernameAvailable(String username) {
        if (userRepository.existsByUsername(username)) {
            throw new IdentityConflictException("Username '" + username + "' is already taken");
        }
    }

    private void assertEmailAvailable(String email) {
        if (userRepository.existsByEmail(email)) {
            throw new IdentityConflictException("Email '" + email + "' is already registered");
        }
    }

    private void publishUserRegisteredEvent(User user) {
        try {
            String payload = String.format(
                    "{\"userId\":\"%s\",\"username\":\"%s\",\"role\":\"%s\"}",
                    user.getId(), user.getUsername(), user.getRole()
            );
            kafkaTemplate.send("user-registered", user.getId(), payload);
        } catch (Exception e) {
            log.warn("Kafka event publication skipped: {}", e.getMessage());
        }
    }

    private AuthResponse buildAuthResponse(User user, String token) {
        return AuthResponse.builder()
                .token(token)
                .build();
    }

    private UserResponse toUserResponse(User user) {
        return UserResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .name(user.getName())
                .role(user.getRole().name())
                .avatarUrl(user.getAvatarUrl())
                .build();
    }
}
