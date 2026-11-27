package com.buy01.userservice.controller;

import com.buy01.userservice.dto.*;
import com.buy01.userservice.model.User;
import com.buy01.userservice.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(UserController.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("UserController Unit Tests")
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private UserService userService;

    @Test
    @DisplayName("POST /auth/register should return 201 Created on valid input")
    void testRegisterEndpoint() throws Exception {
        RegisterRequest req = new RegisterRequest();
        req.setUsername("newuser");
        req.setEmail("new@example.com");
        req.setPassword("pass12345");
        req.setName("New User");
        req.setRole(User.Role.CLIENT);

        AuthResponse resp = AuthResponse.builder().token("jwt-token-123").build();
        when(userService.register(any(RegisterRequest.class))).thenReturn(resp);

        mockMvc.perform(post("/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").value("jwt-token-123"));
    }

    @Test
    @DisplayName("POST /auth/login should return 200 OK with valid credentials")
    void testLoginEndpoint() throws Exception {
        LoginRequest req = new LoginRequest();
        req.setUsername("johndoe");
        req.setPassword("pass123");

        AuthResponse resp = AuthResponse.builder().token("jwt-token-abc").build();
        when(userService.login(any(LoginRequest.class))).thenReturn(resp);

        mockMvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt-token-abc"));
    }

    @Test
    @DisplayName("GET /me should return user profile when authenticated")
    void testGetProfileEndpoint() throws Exception {
        UserResponse profile = UserResponse.builder()
                .id("u1")
                .username("johndoe")
                .email("john@example.com")
                .name("John Doe")
                .role("CLIENT")
                .build();

        when(userService.getProfile("u1")).thenReturn(profile);

        mockMvc.perform(get("/me")
                .header("X-User-Id", "u1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("johndoe"))
                .andExpect(jsonPath("$.role").value("CLIENT"));
    }

    @Test
    @DisplayName("GET /me should return 401 when callerId is missing")
    void testGetProfileUnauthenticated() throws Exception {
        mockMvc.perform(get("/me"))
                .andExpect(status().isUnauthorized());
    }
}

