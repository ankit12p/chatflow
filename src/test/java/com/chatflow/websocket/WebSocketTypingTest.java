package com.chatflow.websocket;

import com.chatflow.auth.JwtService;
import com.chatflow.message.dto.TypingIndicator;
import com.chatflow.message.dto.TypingRequest;
import com.chatflow.user.User;
import com.chatflow.user.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import java.lang.reflect.Type;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class WebSocketTypingTest {

    @LocalServerPort private int port;

    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    private User createUser() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        User u = new User();
        u.setUsername("typing-user-" + suffix);
        u.setEmail("typing-" + suffix + "@example.com");
        u.setPassword(passwordEncoder.encode("password123"));
        u.setDisplayName("Typing User");
        return userRepository.saveAndFlush(u);
    }

    private WebSocketStompClient newStompClient() {
        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
        ObjectMapper om = new ObjectMapper();
        om.registerModule(new JavaTimeModule());
        MappingJackson2MessageConverter converter = new MappingJackson2MessageConverter();
        converter.setObjectMapper(om);
        client.setMessageConverter(converter);
        return client;
    }

    @Test
    void typingEvent_broadcastsToSubscriber() throws Exception {
        User alice = createUser();
        String token = jwtService.generateToken(alice);

        WebSocketStompClient client = newStompClient();
        StompHeaders connectHeaders = new StompHeaders();
        connectHeaders.add("Authorization", "Bearer " + token);

        CompletableFuture<StompSession> future = client.connectAsync(
            "ws://localhost:" + port + "/ws",
            new WebSocketHttpHeaders(),
            connectHeaders,
            new StompSessionHandlerAdapter() {}
        );
        StompSession session = future.get(5, TimeUnit.SECONDS);

        try {
            BlockingQueue<TypingIndicator> received = new LinkedBlockingQueue<>();
            session.subscribe("/topic/room.42.typing", new StompFrameHandler() {
                @Override
                public Type getPayloadType(StompHeaders headers) {
                    return TypingIndicator.class;
                }

                @Override
                public void handleFrame(StompHeaders headers, Object payload) {
                    received.add((TypingIndicator) payload);
                }
            });

            Thread.sleep(500);

            StompHeaders sendHeaders = new StompHeaders();
            sendHeaders.setDestination("/app/rooms/42/typing");
            sendHeaders.setContentType(MediaType.APPLICATION_JSON);
            session.send(sendHeaders, new TypingRequest(true));

            TypingIndicator got = received.poll(5, TimeUnit.SECONDS);

            assertThat(got).as("typing broadcast should arrive within 5s").isNotNull();
            assertThat(got.roomId()).isEqualTo(42L);
            assertThat(got.username()).isEqualTo(alice.getUsername());
            assertThat(got.displayName()).isEqualTo("Typing User");
            assertThat(got.typing()).isTrue();
        } finally {
            session.disconnect();
            client.stop();
        }
    }

    @Test
    void typingFalseEvent_broadcastsStop() throws Exception {
        User bob = createUser();
        String token = jwtService.generateToken(bob);

        WebSocketStompClient client = newStompClient();
        StompHeaders connectHeaders = new StompHeaders();
        connectHeaders.add("Authorization", "Bearer " + token);

        CompletableFuture<StompSession> future = client.connectAsync(
            "ws://localhost:" + port + "/ws",
            new WebSocketHttpHeaders(),
            connectHeaders,
            new StompSessionHandlerAdapter() {}
        );
        StompSession session = future.get(5, TimeUnit.SECONDS);

        try {
            BlockingQueue<TypingIndicator> received = new LinkedBlockingQueue<>();
            session.subscribe("/topic/room.43.typing", new StompFrameHandler() {
                @Override
                public Type getPayloadType(StompHeaders headers) {
                    return TypingIndicator.class;
                }

                @Override
                public void handleFrame(StompHeaders headers, Object payload) {
                    received.add((TypingIndicator) payload);
                }
            });

            Thread.sleep(500);

            StompHeaders sendHeaders = new StompHeaders();
            sendHeaders.setDestination("/app/rooms/43/typing");
            sendHeaders.setContentType(MediaType.APPLICATION_JSON);
            session.send(sendHeaders, new TypingRequest(false));

            TypingIndicator got = received.poll(5, TimeUnit.SECONDS);

            assertThat(got).isNotNull();
            assertThat(got.typing()).isFalse();
            assertThat(got.username()).isEqualTo(bob.getUsername());
        } finally {
            session.disconnect();
            client.stop();
        }
    }
}