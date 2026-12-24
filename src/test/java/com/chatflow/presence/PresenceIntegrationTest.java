package com.chatflow.presence;

import com.chatflow.auth.JwtService;
import com.chatflow.room.ChatRoom;
import com.chatflow.room.ChatRoomRepository;
import com.chatflow.room.RoomMember;
import com.chatflow.room.RoomMemberRepository;
import com.chatflow.room.RoomRole;
import com.chatflow.user.User;
import com.chatflow.user.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import java.lang.reflect.Type;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PresenceIntegrationTest {

    @LocalServerPort private int port;

    @Autowired private StringRedisTemplate redis;
    @Autowired private UserRepository userRepository;
    @Autowired private ChatRoomRepository chatRoomRepository;
    @Autowired private RoomMemberRepository roomMemberRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private PresenceService presenceService;
    @Autowired private MockMvc mockMvc;

    @AfterEach
    void cleanup() {
        Set<String> keys = redis.keys("presence:room:*");
        if (keys != null && !keys.isEmpty()) {
            redis.delete(keys);
        }
    }

    private User createUser(String prefix) {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        User u = new User();
        u.setUsername(prefix + "-" + suffix);
        u.setEmail(prefix + "-" + suffix + "@example.com");
        u.setPassword(passwordEncoder.encode("password123"));
        u.setDisplayName(prefix);
        return userRepository.saveAndFlush(u);
    }

    private ChatRoom createRoomWithOwner(User owner, String namePrefix, boolean priv) {
        String name = namePrefix + "-" + UUID.randomUUID().toString().substring(0, 8);
        ChatRoom r = new ChatRoom();
        r.setName(name);
        r.setCreatedBy(owner);
        r.setPrivate(priv);
        ChatRoom saved = chatRoomRepository.saveAndFlush(r);
        RoomMember m = new RoomMember();
        m.setRoom(saved);
        m.setUser(owner);
        m.setRole(RoomRole.OWNER);
        roomMemberRepository.saveAndFlush(m);
        return saved;
    }

    private String bearer(User u) {
        return "Bearer " + jwtService.generateToken(u);
    }

    // ---------- Multi-session service test ----------

    @Test
    void service_handlesMultiSessionCorrectly() {
        User alice = createUser("presence-multi");
        ChatRoom room = createRoomWithOwner(alice, "presence-multi-room", false);

        presenceService.userSubscribed("sess-1", alice.getUsername(), room.getId());
        assertThat(presenceService.getOnlineUsers(room.getId(), alice))
            .contains(alice.getUsername());

        presenceService.userSubscribed("sess-2", alice.getUsername(), room.getId());
        assertThat(presenceService.getOnlineUsers(room.getId(), alice))
            .contains(alice.getUsername());

        // Disconnect first session — user still online (other session active)
        presenceService.sessionDisconnected("sess-1");
        assertThat(presenceService.getOnlineUsers(room.getId(), alice))
            .contains(alice.getUsername());

        // Disconnect last session — user offline
        presenceService.sessionDisconnected("sess-2");
        assertThat(presenceService.getOnlineUsers(room.getId(), alice)).isEmpty();
    }

    // ---------- End-to-end WebSocket test ----------

    @Test
    void fullFlow_subscribe_showsOnline_disconnect_removesUser() throws Exception {
        User alice = createUser("presence-flow");
        ChatRoom room = createRoomWithOwner(alice, "presence-flow-room", false);
        String token = jwtService.generateToken(alice);

        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
        ObjectMapper om = new ObjectMapper();
        om.registerModule(new JavaTimeModule());
        MappingJackson2MessageConverter converter = new MappingJackson2MessageConverter();
        converter.setObjectMapper(om);
        client.setMessageConverter(converter);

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
            session.subscribe("/topic/room." + room.getId(), new StompFrameHandler() {
                @Override
                public Type getPayloadType(StompHeaders headers) {
                    return Object.class;
                }

                @Override
                public void handleFrame(StompHeaders headers, Object payload) {
                    // ignore — we only care about presence
                }
            });

            // Poll until presence registered
            long deadline = System.currentTimeMillis() + 5000;
            Set<String> online = Set.of();
            while (System.currentTimeMillis() < deadline) {
                online = presenceService.getOnlineUsers(room.getId(), alice);
                if (online.contains(alice.getUsername())) break;
                Thread.sleep(200);
            }
            assertThat(online).contains(alice.getUsername());

            mockMvc.perform(get("/api/rooms/" + room.getId() + "/online")
                    .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roomId").value(room.getId()))
                .andExpect(jsonPath("$.count").value(1))
                .andExpect(jsonPath("$.users", hasItem(alice.getUsername())));

            // Disconnect
            session.disconnect();

            // Poll until presence cleared
            deadline = System.currentTimeMillis() + 5000;
            while (System.currentTimeMillis() < deadline) {
                online = presenceService.getOnlineUsers(room.getId(), alice);
                if (online.isEmpty()) break;
                Thread.sleep(200);
            }
            assertThat(online).isEmpty();

            mockMvc.perform(get("/api/rooms/" + room.getId() + "/online")
                    .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(0))
                .andExpect(jsonPath("$.users").isEmpty());
        } finally {
            try { client.stop(); } catch (Exception ignored) {}
        }
    }

    // ---------- Access control ----------

    @Test
    void onlineEndpoint_privateRoom_nonMemberForbidden() throws Exception {
        User alice = createUser("presence-priv-owner");
        User bob = createUser("presence-priv-intruder");
        ChatRoom room = createRoomWithOwner(alice, "presence-priv-room", true);

        mockMvc.perform(get("/api/rooms/" + room.getId() + "/online")
                .header("Authorization", bearer(bob)))
            .andExpect(status().isForbidden());
    }

    @Test
    void onlineEndpoint_withoutAuth_returns401() throws Exception {
        mockMvc.perform(get("/api/rooms/1/online"))
            .andExpect(status().isUnauthorized());
    }
}