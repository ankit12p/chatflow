package com.chatflow.websocket;

import com.chatflow.auth.JwtService;
import com.chatflow.dm.dto.DmMessageResponse;
import com.chatflow.dm.dto.SendDmRequest;
import com.chatflow.user.User;

import com.chatflow.user.UserRepository;
import com.chatflow.friend.FriendshipService;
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
class WebSocketDmTest {

    @LocalServerPort private int port;

    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private FriendshipService friendshipService;

    private User createUser(String prefix) {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        User u = new User();
        u.setUsername(prefix + "-" + suffix);
        u.setEmail(prefix + "-" + suffix + "@example.com");
        u.setPassword(passwordEncoder.encode("password123"));
        u.setDisplayName(prefix + " User");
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

    private StompSession connect(WebSocketStompClient client, String token) throws Exception {
        StompHeaders connectHeaders = new StompHeaders();
        connectHeaders.add("Authorization", "Bearer " + token);
        CompletableFuture<StompSession> future = client.connectAsync(
            "ws://localhost:" + port + "/ws",
            new WebSocketHttpHeaders(),
            connectHeaders,
            new StompSessionHandlerAdapter() {}
        );
        return future.get(5, TimeUnit.SECONDS);
    }

    private StompFrameHandler handler(BlockingQueue<DmMessageResponse> queue) {
        return new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return DmMessageResponse.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                queue.add((DmMessageResponse) payload);
            }
        };
    }

    @Test
    void sendDm_deliversToBothSenderAndRecipient() throws Exception {
        User alice = createUser("dm-ws-alice");
        User bob = createUser("dm-ws-bob");
        friendshipService.addFriend(alice, bob.getId());

        String aliceToken = jwtService.generateToken(alice);
        String bobToken = jwtService.generateToken(bob);

        WebSocketStompClient aliceClient = newStompClient();
        WebSocketStompClient bobClient = newStompClient();
        StompSession aliceSession = connect(aliceClient, aliceToken);
        StompSession bobSession = connect(bobClient, bobToken);

        try {
            BlockingQueue<DmMessageResponse> aliceQ = new LinkedBlockingQueue<>();
            BlockingQueue<DmMessageResponse> bobQ = new LinkedBlockingQueue<>();

            aliceSession.subscribe("/user/queue/dm", handler(aliceQ));
            bobSession.subscribe("/user/queue/dm", handler(bobQ));

            Thread.sleep(500);

            StompHeaders sendHeaders = new StompHeaders();
            sendHeaders.setDestination("/app/dm/" + bob.getUsername() + "/send");
            sendHeaders.setContentType(MediaType.APPLICATION_JSON);
            aliceSession.send(sendHeaders, new SendDmRequest("hi bob"));

            DmMessageResponse aliceGot = aliceQ.poll(5, TimeUnit.SECONDS);
            DmMessageResponse bobGot = bobQ.poll(5, TimeUnit.SECONDS);

            assertThat(aliceGot).as("sender should receive their DM echo").isNotNull();
            assertThat(aliceGot.content()).isEqualTo("hi bob");
            assertThat(aliceGot.senderUsername()).isEqualTo(alice.getUsername());
            assertThat(aliceGot.recipientUsername()).isEqualTo(bob.getUsername());

            assertThat(bobGot).as("recipient should receive the DM").isNotNull();
            assertThat(bobGot.id()).isEqualTo(aliceGot.id());
            assertThat(bobGot.content()).isEqualTo("hi bob");
        } finally {
            aliceSession.disconnect();
            bobSession.disconnect();
            aliceClient.stop();
            bobClient.stop();
        }
    }
}