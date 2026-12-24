package com.chatflow.user;

import com.chatflow.auth.JwtService;
import com.chatflow.friend.FriendshipService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class UserSearchControllerIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private FriendshipService friendshipService;

    private User createUser(String username, String displayName) {
        User u = new User();
        u.setUsername(username);
        u.setEmail(username + "@example.com");
        u.setPassword(passwordEncoder.encode("password123"));
        u.setDisplayName(displayName);
        return userRepository.saveAndFlush(u);
    }

    private String bearer(User u) {
        return "Bearer " + jwtService.generateToken(u);
    }

    @Test
    void search_withoutAuth_returns401() throws Exception {
        mockMvc.perform(get("/api/users/search?q=alice"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void search_matchesUsernameCaseInsensitive() throws Exception {
        User alice = createUser("alice-search", "Alice");
        createUser("bob-search", "Bob");
        createUser("charlie-search", "Charlie");

        mockMvc.perform(get("/api/users/search?q=BOB")
                .header("Authorization", bearer(alice)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content.length()").value(1))
            .andExpect(jsonPath("$.content[0].username").value("bob-search"))
            .andExpect(jsonPath("$.content[0].displayName").value("Bob"));
    }

    @Test
    void search_matchesDisplayNameSubstring() throws Exception {
        User searcher = createUser("searcher-1", "Searcher");
        createUser("target-user", "Special Display Name");

        mockMvc.perform(get("/api/users/search?q=Special Display")
                .header("Authorization", bearer(searcher)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].username").value("target-user"));
    }

    @Test
    void search_excludesSelf() throws Exception {
        User me = createUser("self-search-me", "Me");
        createUser("self-search-other", "Other");

        mockMvc.perform(get("/api/users/search?q=self-search")
                .header("Authorization", bearer(me)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content.length()").value(1))
            .andExpect(jsonPath("$.content[0].username").value("self-search-other"));
    }

    @Test
    void search_responseDoesNotContainEmail() throws Exception {
        User me = createUser("no-email-searcher", "Searcher");
        createUser("no-email-target", "Target");

        mockMvc.perform(get("/api/users/search?q=no-email-target")
                .header("Authorization", bearer(me)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].username").value("no-email-target"))
            .andExpect(jsonPath("$.content[0].email").doesNotExist())
            .andExpect(jsonPath("$.content[0].password").doesNotExist());
    }

    @Test
    void search_emptyQuery_returnsEmpty() throws Exception {
        User me = createUser("empty-search-me", "Me");

        mockMvc.perform(get("/api/users/search?q=")
                .header("Authorization", bearer(me)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content.length()").value(0))
            .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void search_noQueryParam_returnsEmpty() throws Exception {
        User me = createUser("no-param-me", "Me");

        mockMvc.perform(get("/api/users/search")
                .header("Authorization", bearer(me)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content.length()").value(0));
    }

    @Test
    void search_pagination_works() throws Exception {
        User me = createUser("page-search-me", "Me");
        for (int i = 0; i < 5; i++) {
            createUser("page-hit-" + i, "Hit " + i);
        }

        mockMvc.perform(get("/api/users/search?q=page-hit&page=0&size=2")
                .header("Authorization", bearer(me)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content.length()").value(2))
            .andExpect(jsonPath("$.size").value(2))
            .andExpect(jsonPath("$.totalElements").value(5))
            .andExpect(jsonPath("$.totalPages").value(3));
    }

    @Test
    void search_isFriendFlagFalseForStranger() throws Exception {
        User me = createUser("fl-me", "Me");
        createUser("fl-stranger", "Stranger");

        mockMvc.perform(get("/api/users/search?q=fl-stranger")
                .header("Authorization", bearer(me)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].isFriend").value(false));
    }

    @Test
    void search_isFriendFlagTrueForFriend() throws Exception {
        User me = createUser("ff-me", "Me");
        User friend = createUser("ff-friend", "Friend");
        friendshipService.addFriend(me, friend.getId());

        mockMvc.perform(get("/api/users/search?q=ff-friend")
                .header("Authorization", bearer(me)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].isFriend").value(true));
    }
}