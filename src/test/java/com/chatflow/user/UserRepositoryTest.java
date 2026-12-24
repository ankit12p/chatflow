package com.chatflow.user;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    @Test
    void savesAndFindsUserByUsername() {
        User user = new User();
        user.setUsername("alice");
        user.setEmail("alice@example.com");
        user.setPassword("hashed-password");
        user.setDisplayName("Alice");

        User saved = userRepository.save(user);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
        assertThat(userRepository.findByUsername("alice")).isPresent();
        assertThat(userRepository.findByEmail("alice@example.com")).isPresent();
        assertThat(userRepository.existsByUsername("alice")).isTrue();
    }

    @Test
    void search_matchesUsernameCaseInsensitive() {
        userRepository.save(createUser("charlie", "charlie@example.com", "Charlie"));
        userRepository.save(createUser("bobby", "bobby@example.com", "Bobby"));

        Page<User> page = userRepository.searchByUsernameOrDisplayName(
            "CHARL", 999L, PageRequest.of(0, 10));

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent().get(0).getUsername()).isEqualTo("charlie");
    }

    @Test
    void search_matchesDisplayNameSubstring() {
        userRepository.save(createUser("dana", "dana@example.com", "Dana Scully"));

        Page<User> page = userRepository.searchByUsernameOrDisplayName(
            "scully", 999L, PageRequest.of(0, 10));

        assertThat(page.getContent()).anyMatch(x -> x.getUsername().equals("dana"));
    }

    @Test
    void search_excludesCurrentUser() {
        User me = userRepository.save(createUser("srch-me", "srch-me@example.com", "Me"));
        userRepository.save(createUser("srch-other", "srch-other@example.com", "Other"));

        Page<User> page = userRepository.searchByUsernameOrDisplayName(
            "srch-", me.getId(), PageRequest.of(0, 10));

        assertThat(page.getContent()).hasSize(1);
        assertThat(page.getContent().get(0).getUsername()).isEqualTo("srch-other");
    }

    private User createUser(String username, String email, String displayName) {
        User u = new User();
        u.setUsername(username);
        u.setEmail(email);
        u.setPassword("$2a$h");
        u.setDisplayName(displayName);
        return u;
    }
}