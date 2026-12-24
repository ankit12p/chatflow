package com.chatflow.websocket;

import com.chatflow.auth.JwtService;
import com.chatflow.message.dto.MessageResponse;
import com.chatflow.message.dto.SendMessageRequest;
import com.chatflow.room.ChatRoom;
import com.chatflow.room.ChatRoomRepository;
import com.chatflow.room.RoomMember;
import com.chatflow.room.RoomMemberRepository;
import com.chatflow.room.RoomRole;
import com.chatflow.user.User;
import com.chatflow.user.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.StompCommand;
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
class WebSocketMessagingTest {

    @LocalServerPort private int port;

    @Autowired private UserRepository userRepository;
    @Autowired private ChatRoomRepository chatRoomRepository;
    @Autowired private RoomMemberRepository roomMemberRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    private User createUser() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        User u = new User();
        u.setUsername("wsmsg-user-" + suffix);
        u.setEmail("wsmsg-" + suffix + "@example.com");
        u.setPassword(passwordEncoder.encode("password123"));
        u.setDisplayName("WS Msg User");
        return userRepository.saveAndFlush(u);
    }

    private ChatRoom createRoomWithOwner(User owner) {
        String name = "wsmsg-room-" + UUID.randomUUID().toString().substring(0, 8);
        ChatRoom r = new ChatRoom();
        r.setName(name);
        r.setCreatedBy(owner);
        ChatRoom saved = chatRoomRepository.saveAndFlush(r);
        RoomMember m = new RoomMember();
        m.setRoom(saved);
        m.setUser(owner);
        m.setRole(RoomRole.OWNER);
        roomMemberRepository.saveAndFlush(m);
        return saved;
    }

    private WebSocketStompClient newStompClient() {
        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());

        // Client-side ObjectMapper needs JSR-310 to deserialize Instant (MessageResponse.sentAt).
        ObjectMapper om = new ObjectMapper();
        om.registerModule(new JavaTimeModule());
        om.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        MappingJackson2MessageConverter converter = new MappingJackson2MessageConverter();
        converter.setObjectMapper(om);
        client.setMessageConverter(converter);
        return client;
    }

    @Test
    void sendMessage_broadcastsToSubscriber() throws Exception {
        User alice = createUser();
        ChatRoom room = createRoomWithOwner(alice);
        String token = jwtService.generateToken(alice);

        WebSocketStompClient client = newStompClient();

        StompHeaders connectHeaders = new StompHeaders();
        connectHeaders.add("Authorization", "Bearer " + token);

        StompSessionHandlerAdapter handler = new StompSessionHandlerAdapter() {
            @Override
            public void handleException(StompSession session, StompCommand command,
                                        StompHeaders headers, byte[] payload, Throwable exception) {
                System.err.println("[STOMP CLIENT] exception on " + command + ": " + exception);
                exception.printStackTrace();
            }

            @Override
            public void handleTransportError(StompSession session, Throwable exception) {
                System.err.println("[STOMP CLIENT] transport error: " + exception);
                exception.printStackTrace();
            }
        };

        CompletableFuture<StompSession> future = client.connectAsync(
            "ws://localhost:" + port + "/ws",
            new WebSocketHttpHeaders(),
            connectHeaders,
            handler
        );
        StompSession session = future.get(5, TimeUnit.SECONDS);

        try {
            BlockingQueue<MessageResponse> received = new LinkedBlockingQueue<>();
            session.subscribe("/topic/room." + room.getId(), new StompFrameHandler() {
                @Override
                public Type getPayloadType(StompHeaders headers) {
                    return MessageResponse.class;
                }

                @Override
                public void handleFrame(StompHeaders headers, Object payload) {
                    received.add((MessageResponse) payload);
                }
            });

            Thread.sleep(500);

            StompHeaders sendHeaders = new StompHeaders();
            sendHeaders.setDestination("/app/rooms/" + room.getId() + "/send");
            sendHeaders.setContentType(MediaType.APPLICATION_JSON);
            session.send(sendHeaders, new SendMessageRequest("hello world"));

            MessageResponse got = received.poll(5, TimeUnit.SECONDS);

            assertThat(got).as("broadcast should arrive within 5s").isNotNull();
            assertThat(got.content()).isEqualTo("hello world");
            assertThat(got.senderUsername()).isEqualTo(alice.getUsername());
            assertThat(got.roomId()).isEqualTo(room.getId());
            assertThat(got.id()).isNotNull();
        } finally {
            session.disconnect();
            client.stop();
        }
    }
}