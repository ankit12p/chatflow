package com.chatflow.auth;

import com.chatflow.auth.dto.RegisterRequest;
import com.chatflow.auth.dto.UserResponse;
import com.chatflow.user.User;
import com.chatflow.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, passwordEncoder);
    }

    @Test
    void register_shouldSaveUserWithHashedPassword() {
        RegisterRequest req = new RegisterRequest("alice", "alice@example.com", "password123", "Alice");
        when(userRepository.existsByUsername("alice")).thenReturn(false);
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("$2a$hashed");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(1L);
            u.setCreatedAt(Instant.now());
            u.setUpdatedAt(Instant.now());
            return u;
        });

        UserResponse response = authService.register(req);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.username()).isEqualTo("alice");
        assertThat(response.email()).isEqualTo("alice@example.com");
        assertThat(response.displayName()).isEqualTo("Alice");

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertThat(saved.getPassword()).isEqualTo("$2a$hashed");
        assertThat(saved.getPassword()).isNotEqualTo("password123");
    }

    @Test
    void register_shouldDefaultDisplayNameToUsername() {
        RegisterRequest req = new RegisterRequest("bob", "bob@example.com", "password123", null);
        when(userRepository.existsByUsername("bob")).thenReturn(false);
        when(userRepository.existsByEmail("bob@example.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("$2a$hash");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse response = authService.register(req);

        assertThat(response.displayName()).isEqualTo("bob");
    }

    @Test
    void register_shouldThrowWhenUsernameTaken() {
        RegisterRequest req = new RegisterRequest("alice", "alice2@example.com", "password123", "Alice");
        when(userRepository.existsByUsername("alice")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(req))
            .isInstanceOf(UserAlreadyExistsException.class)
            .hasMessageContaining("Username");
    }

    @Test
    void register_shouldThrowWhenEmailTaken() {
        RegisterRequest req = new RegisterRequest("charlie", "alice@example.com", "password123", "Charlie");
        when(userRepository.existsByUsername("charlie")).thenReturn(false);
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(req))
            .isInstanceOf(UserAlreadyExistsException.class)
            .hasMessageContaining("Email");
    }
}