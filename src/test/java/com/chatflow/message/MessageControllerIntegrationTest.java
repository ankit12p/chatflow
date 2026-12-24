package com.chatflow.message;

import com.chatflow.auth.JwtService;
import com.chatflow.room.ChatRoom;
import com.chatflow.room.ChatRoomRepository;
import com.chatflow.room.RoomMember;
import com.chatflow.room.RoomMemberRepository;
import com.chatflow.room.RoomRole;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MessageControllerIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private ChatRoomRepository chatRoomRepository;
    @Autowired private RoomMemberRepository roomMemberRepository;
    @Autowired private MessageRepository messageRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    private User createUser(String username) {
        User u = new User();
        u.setUsername(username);
        u.setEmail(username + "@example.com");
        u.setPassword(passwordEncoder.encode("password123"));
        u.setDisplayName(username);
        return userRepository.saveAndFlush(u);
    }

    private ChatRoom createRoom(String name, User owner, boolean priv) {
        ChatRoom r = new ChatRoom();
        r.setName(name);
        r.setCreatedBy(owner);
        r.setPrivate(priv);
        ChatRoom saved = chatRoomRepository.saveAndFlush(r);
        RoomMember m = new RoomMember();
        m.setRoom(saved); m.setUser(owner); m.setRole(RoomRole.OWNER);
        roomMemberRepository.saveAndFlush(m);
        return saved;
    }

    private Message createMessage(ChatRoom room, User sender, String content) {
        Message m = new Message();
        m.setRoom(room); m.setSender(sender); m.setContent(content);
        return messageRepository.saveAndFlush(m);
    }

    private String bearer(User u) {
        return "Bearer " + jwtService.generateToken(u);
    }

    @Test
    void history_withoutAuth_returns401() throws Exception {
        mockMvc.perform(get("/api/rooms/1/messages"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void history_publicRoom_anyUserCanRead() throws Exception {
        User alice = createUser("hist-alice");
        User bob = createUser("hist-bob");
        ChatRoom room = createRoom("hist-pub", alice, false);
        createMessage(room, alice, "hello");
        createMessage(room, alice, "world");

        mockMvc.perform(get("/api/rooms/" + room.getId() + "/messages")
                .header("Authorization", bearer(bob)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content.length()").value(2))
            .andExpect(jsonPath("$.content[0].content").value("world"))
            .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void history_privateRoom_nonMemberForbidden() throws Exception {
        User alice = createUser("hist-priv-owner");
        User bob = createUser("hist-priv-intruder");
        ChatRoom room = createRoom("hist-priv", alice, true);
        createMessage(room, alice, "secret");

        mockMvc.perform(get("/api/rooms/" + room.getId() + "/messages")
                .header("Authorization", bearer(bob)))
            .andExpect(status().isForbidden());
    }

    @Test
    void history_privateRoom_memberAllowed() throws Exception {
        User alice = createUser("hist-priv-mem");
        ChatRoom room = createRoom("hist-priv-mem-room", alice, true);
        createMessage(room, alice, "hello member");

        mockMvc.perform(get("/api/rooms/" + room.getId() + "/messages")
                .header("Authorization", bearer(alice)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].content").value("hello member"));
    }

    @Test
    void history_pagination_respectsPageAndSize() throws Exception {
        User alice = createUser("hist-page");
        ChatRoom room = createRoom("hist-page-room", alice, false);
        for (int i = 1; i <= 5; i++) {
            createMessage(room, alice, "m" + i);
        }

        mockMvc.perform(get("/api/rooms/" + room.getId() + "/messages?page=0&size=2")
                .header("Authorization", bearer(alice)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content.length()").value(2))
            .andExpect(jsonPath("$.size").value(2))
            .andExpect(jsonPath("$.totalElements").value(5))
            .andExpect(jsonPath("$.totalPages").value(3));
    }

    @Test
    void history_unknownRoom_returns404() throws Exception {
        User alice = createUser("hist-404");
        mockMvc.perform(get("/api/rooms/999999/messages")
                .header("Authorization", bearer(alice)))
            .andExpect(status().isNotFound());
    }
}