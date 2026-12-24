package com.chatflow.auth;

import com.chatflow.auth.dto.UpdateProfileRequest;
import com.chatflow.user.User;
import com.chatflow.user.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ProfileUpdateIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    private User createUser(String username) {
        User u = new User();
        u.setUsername(username);
        u.setEmail(username + "@example.com");
        u.setPassword(passwordEncoder.encode("password123"));
        u.setDisplayName(username);
        return userRepository.saveAndFlush(u);
    }

    @Test
    void patchMe_withoutToken_returns401() throws Exception {
        UpdateProfileRequest req = new UpdateProfileRequest("New Name", null);
        mockMvc.perform(patch("/api/auth/me")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void patchMe_updatesDisplayNameAndAvatarUrl() throws Exception {
        User user = createUser("prof-user");
        String token = jwtService.generateToken(user);

        UpdateProfileRequest req = new UpdateProfileRequest("Updated Name", "https://example.com/avatar.png");
        mockMvc.perform(patch("/api/auth/me")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.username").value("prof-user"))
            .andExpect(jsonPath("$.displayName").value("Updated Name"))
            .andExpect(jsonPath("$.avatarUrl").value("https://example.com/avatar.png"));
    }

    @Test
    void patchMe_blankDisplayName_returns400() throws Exception {
        User user = createUser("prof-bad");
        String token = jwtService.generateToken(user);

        UpdateProfileRequest req = new UpdateProfileRequest("", null);
        mockMvc.perform(patch("/api/auth/me")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("Validation failed"));
    }
}