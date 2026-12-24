package com.chatflow.friend;

import com.chatflow.auth.JwtService;
import com.chatflow.user.User;
import com.chatflow.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class FriendshipControllerIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    private User createUser(String username) {
        User u = new User();
        u.setUsername(username);
        u.setEmail(username + "@x.com");
        u.setPassword(passwordEncoder.encode("password123"));
        u.setDisplayName(username);
        return userRepository.saveAndFlush(u);
    }

    private String bearer(User u) {
        return "Bearer " + jwtService.generateToken(u);
    }

    @Test
    void addFriend_withoutAuth_returns401() throws Exception {
        mockMvc.perform(post("/api/friends/1"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void addFriend_createsFriendship() throws Exception {
        User alice = createUser("fr-alice");
        User bob = createUser("fr-bob");

        mockMvc.perform(post("/api/friends/" + bob.getId())
                .header("Authorization", bearer(alice)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.userId").value(bob.getId()))
            .andExpect(jsonPath("$.username").value("fr-bob"));
    }

    @Test
    void addFriend_idempotent() throws Exception {
        User alice = createUser("fr-idem-a");
        User bob = createUser("fr-idem-b");

        mockMvc.perform(post("/api/friends/" + bob.getId())
                .header("Authorization", bearer(alice)))
            .andExpect(status().isOk());

        mockMvc.perform(post("/api/friends/" + bob.getId())
                .header("Authorization", bearer(alice)))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/friends").header("Authorization", bearer(alice)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void addFriend_selfReturns400() throws Exception {
        User alice = createUser("fr-self");

        mockMvc.perform(post("/api/friends/" + alice.getId())
                .header("Authorization", bearer(alice)))
            .andExpect(status().isBadRequest());
    }

    @Test
    void listFriends_returnsBothDirections() throws Exception {
        User alice = createUser("fr-list-a");
        User bob = createUser("fr-list-b");
        User carol = createUser("fr-list-c");

        mockMvc.perform(post("/api/friends/" + bob.getId())
                .header("Authorization", bearer(alice)))
            .andExpect(status().isOk());
        mockMvc.perform(post("/api/friends/" + carol.getId())
                .header("Authorization", bearer(alice)))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/friends").header("Authorization", bearer(alice)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2));

        // bob should see alice in his list (bidirectional)
        mockMvc.perform(get("/api/friends").header("Authorization", bearer(bob)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].username").value("fr-list-a"));
    }

    @Test
    void removeFriend_removesBoth() throws Exception {
        User alice = createUser("fr-rm-a");
        User bob = createUser("fr-rm-b");

        mockMvc.perform(post("/api/friends/" + bob.getId())
                .header("Authorization", bearer(alice)))
            .andExpect(status().isOk());

        mockMvc.perform(delete("/api/friends/" + bob.getId())
                .header("Authorization", bearer(alice)))
            .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/friends").header("Authorization", bearer(alice)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void suggestions_returnsMutualFriendCandidates() throws Exception {
        User alice = createUser("sug-alice");
        User bob = createUser("sug-bob");
        User carol = createUser("sug-carol");
        User dave = createUser("sug-dave");

        mockMvc.perform(post("/api/friends/" + bob.getId()).header("Authorization", bearer(alice))).andExpect(status().isOk());
        mockMvc.perform(post("/api/friends/" + carol.getId()).header("Authorization", bearer(alice))).andExpect(status().isOk());
        mockMvc.perform(post("/api/friends/" + dave.getId()).header("Authorization", bearer(bob))).andExpect(status().isOk());
        mockMvc.perform(post("/api/friends/" + dave.getId()).header("Authorization", bearer(carol))).andExpect(status().isOk());

        mockMvc.perform(get("/api/friends/suggestions").header("Authorization", bearer(alice)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].username").value("sug-dave"))
            .andExpect(jsonPath("$[0].mutualFriends").value(2))
            .andExpect(jsonPath("$[0].reason").value("2 mutual friends"));
    }

    @Test
    void suggestions_coldStart_returnsRecentUsers() throws Exception {
        User alice = createUser("sug-cold-alice");
        User bob = createUser("sug-cold-bob");

        mockMvc.perform(get("/api/friends/suggestions").header("Authorization", bearer(alice)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.username=='sug-cold-bob')]").isNotEmpty());
    }

    @Test
    void suggestions_withoutAuth_returns401() throws Exception {
        mockMvc.perform(get("/api/friends/suggestions")).andExpect(status().isUnauthorized());
    }
}