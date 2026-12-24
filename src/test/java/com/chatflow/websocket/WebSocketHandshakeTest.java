package com.chatflow.websocket;

import com.chatflow.auth.JwtService;
import com.chatflow.user.User;
import com.chatflow.user.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class WebSocketHandshakeTest {

    @LocalServerPort
    private int port;

    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    private WebSocketStompClient stompClient;

    @BeforeEach
    void setUp() {
        stompClient = new WebSocketStompClient(new StandardWebSocketClient());
    }

    @AfterEach
    void tearDown() {
        if (stompClient != null) {
            stompClient.stop();
        }
    }

    private String wsUrl() {
        return "ws://localhost:" + port + "/ws";
    }

    private User createUser() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        User u = new User();
        u.setUsername("ws-user-" + suffix);
        u.setEmail("ws-" + suffix + "@example.com");
        u.setPassword(passwordEncoder.encode("password123"));
        u.setDisplayName("WS User");
        return userRepository.saveAndFlush(u);
    }

    @Test
    void connectsWithValidJwt() throws Exception {
        User user = createUser();
        String token = jwtService.generateToken(user);

        StompHeaders connectHeaders = new StompHeaders();
        connectHeaders.add("Authorization", "Bearer " + token);

        CompletableFuture<StompSession> future = stompClient.connectAsync(
            wsUrl(),
            new WebSocketHttpHeaders(),
            connectHeaders,
            new StompSessionHandlerAdapter() {}
        );

        StompSession session = future.get(5, TimeUnit.SECONDS);
        try {
            assertThat(session.isConnected()).isTrue();
        } finally {
            session.disconnect();
        }
    }

    @Test
    void rejectsConnectionWithoutJwt() {
        CompletableFuture<StompSession> future = stompClient.connectAsync(
            wsUrl(),
            new WebSocketHttpHeaders(),
            new StompHeaders(),
            new StompSessionHandlerAdapter() {}
        );

        Throwable thrown = catchThrowable(() -> future.get(5, TimeUnit.SECONDS));
        assertThat(thrown).isNotNull();
    }

    @Test
    void rejectsConnectionWithInvalidJwt() {
        StompHeaders connectHeaders = new StompHeaders();
        connectHeaders.add("Authorization", "Bearer not-a-valid-jwt");

        CompletableFuture<StompSession> future = stompClient.connectAsync(
            wsUrl(),
            new WebSocketHttpHeaders(),
            connectHeaders,
            new StompSessionHandlerAdapter() {}
        );

        Throwable thrown = catchThrowable(() -> future.get(5, TimeUnit.SECONDS));
        assertThat(thrown).isNotNull();
    }
}