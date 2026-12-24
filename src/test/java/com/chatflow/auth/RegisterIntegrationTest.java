package com.chatflow.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.chatflow.auth.dto.RegisterRequest;
import com.chatflow.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RegisterIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;

    @Test
    void register_shouldReturn201AndPersistUser() throws Exception {
        RegisterRequest req = new RegisterRequest("dave", "dave@example.com", "password123", "Dave");

        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.username").value("dave"))
            .andExpect(jsonPath("$.displayName").value("Dave"))
            .andExpect(jsonPath("$.password").doesNotExist());

        assertThat(userRepository.findByUsername("dave")).isPresent();
    }

    @Test
    void register_shouldReturn400ForInvalidEmail() throws Exception {
        RegisterRequest req = new RegisterRequest("eve", "not-an-email", "password123", "Eve");

        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("Validation failed"))
            .andExpect(jsonPath("$.fields.email").exists());
    }

    @Test
    void register_shouldReturn409ForDuplicateUsername() throws Exception {
        RegisterRequest first = new RegisterRequest("frank", "frank1@example.com", "password123", "Frank");
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(first)))
            .andExpect(status().isCreated());

        RegisterRequest dup = new RegisterRequest("frank", "frank2@example.com", "password123", "Frank 2");
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(dup)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error").value("Username already taken"));
    }
}