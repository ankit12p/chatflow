package com.chatflow.auth;

import com.chatflow.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private static final String TEST_SECRET = "unit-test-secret-change-me-please-32bytes";
    private JwtService jwtService;
    private User testUser;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(TEST_SECRET, 3_600_000L);
        testUser = new User();
        testUser.setId(42L);
        testUser.setUsername("alice");
    }

    @Test
    void generateToken_shouldProduceValidTokenWithCorrectSubject() {
        String token = jwtService.generateToken(testUser);

        assertThat(token).isNotBlank();
        assertThat(jwtService.isTokenValid(token)).isTrue();
        assertThat(jwtService.extractUsername(token)).isEqualTo("alice");
        assertThat(jwtService.extractUserId(token)).isEqualTo(42L);
    }

    @Test
    void isTokenValid_shouldReturnFalseForGarbageToken() {
        assertThat(jwtService.isTokenValid("not-a-jwt")).isFalse();
        assertThat(jwtService.isTokenValid("")).isFalse();
    }

    @Test
    void isTokenValid_shouldReturnFalseForExpiredToken() throws InterruptedException {
        JwtService shortLived = new JwtService(TEST_SECRET, 1L);
        String token = shortLived.generateToken(testUser);
        Thread.sleep(50L);

        assertThat(shortLived.isTokenValid(token)).isFalse();
    }

    @Test
    void isTokenValid_shouldReturnFalseWhenSecretChanges() {
        String token = jwtService.generateToken(testUser);
        JwtService differentSecret = new JwtService("completely-different-secret-key-for-testing-32b", 3_600_000L);

        assertThat(differentSecret.isTokenValid(token)).isFalse();
    }
}