package com.buy01.userservice.service;

import com.buy01.userservice.dto.*;
import com.buy01.userservice.exception.AccountNotFoundException;
import com.buy01.userservice.exception.AuthenticationFailedException;
import com.buy01.userservice.exception.IdentityConflictException;
import com.buy01.userservice.model.User;
import com.buy01.userservice.repository.UserRepository;
import com.buy01.userservice.security.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("UserService Unit Tests")
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtUtil jwtUtil;

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    @InjectMocks
    private UserService userService;

    private User sampleUser;

    @BeforeEach
    void setUp() {
        sampleUser = User.builder()
                .id("u1")
                .username("seller1")
                .email("seller1@example.com")
                .password("encoded_pass")
                .name("Seller One")
                .role(User.Role.SELLER)
                .build();
    }

    @Test
    @DisplayName("Should successfully register a new user")
    void testRegisterSuccess() {
        RegisterRequest req = new RegisterRequest();
        req.setUsername("newuser");
        req.setEmail("new@example.com");
        req.setPassword("secret123");
        req.setName("New User");
        req.setRole(User.Role.CLIENT);

        when(userRepository.existsByUsername("newuser")).thenReturn(false);
        when(userRepository.existsByEmail("new@example.com")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenReturn(sampleUser);
        when(jwtUtil.generateToken(anyString(), anyString(), anyString())).thenReturn("mock-jwt");

        AuthResponse resp = userService.register(req);

        assertNotNull(resp);
        assertEquals("mock-jwt", resp.getToken());
        verify(userRepository, times(1)).save(any(User.class));
    }

    @Test
    @DisplayName("Should fail registration when username is taken")
    void testRegisterDuplicateUsername() {
        RegisterRequest req = new RegisterRequest();
        req.setUsername("seller1");
        req.setEmail("unique@example.com");

        when(userRepository.existsByUsername("seller1")).thenReturn(true);

        assertThrows(IdentityConflictException.class, () -> userService.register(req));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Should login successfully with valid credentials")
    void testLoginSuccess() {
        LoginRequest req = new LoginRequest();
        req.setUsername("seller1");
        req.setPassword("pass123");

        when(userRepository.findByUsername("seller1")).thenReturn(Optional.of(sampleUser));
        when(passwordEncoder.matches("pass123", "encoded_pass")).thenReturn(true);
        when(jwtUtil.generateToken("u1", "seller1", "SELLER")).thenReturn("valid-token");

        AuthResponse resp = userService.login(req);

        assertNotNull(resp);
        assertEquals("valid-token", resp.getToken());
    }

    @Test
    @DisplayName("Should fail login with wrong password")
    void testLoginWrongPassword() {
        LoginRequest req = new LoginRequest();
        req.setUsername("seller1");
        req.setPassword("wrongpass");

        when(userRepository.findByUsername("seller1")).thenReturn(Optional.of(sampleUser));
        when(passwordEncoder.matches("wrongpass", "encoded_pass")).thenReturn(false);

        assertThrows(AuthenticationFailedException.class, () -> userService.login(req));
    }

    @Test
    @DisplayName("Should get profile for existing user")
    void testGetProfileSuccess() {
        when(userRepository.findById("u1")).thenReturn(Optional.of(sampleUser));

        UserResponse resp = userService.getProfile("u1");

        assertNotNull(resp);
        assertEquals("seller1", resp.getUsername());
        assertEquals("SELLER", resp.getRole());
    }

    @Test
    @DisplayName("Should throw AccountNotFoundException for non-existent profile")
    void testGetProfileNotFound() {
        when(userRepository.findById("non-existent")).thenReturn(Optional.empty());

        assertThrows(AccountNotFoundException.class, () -> userService.getProfile("non-existent"));
    }
}

