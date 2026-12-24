package com.chatflow.room;

import com.chatflow.auth.JwtService;
import com.chatflow.room.dto.CreateRoomRequest;
import com.chatflow.user.User;
import com.chatflow.user.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RoomControllerIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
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

    private String bearer(User u) {
        return "Bearer " + jwtService.generateToken(u);
    }

    private Long createRoomAndReturnId(User user, String name, boolean priv) throws Exception {
        CreateRoomRequest req = new CreateRoomRequest(name, "desc", priv);
        MvcResult res = mockMvc.perform(post("/api/rooms")
                .header("Authorization", bearer(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isCreated())
            .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    void createRoom_withoutAuth_returns401() throws Exception {
        CreateRoomRequest req = new CreateRoomRequest("no-auth-room", "desc", false);
        mockMvc.perform(post("/api/rooms")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void createRoom_withAuth_returns201() throws Exception {
        User alice = createUser("alice-cr");
        CreateRoomRequest req = new CreateRoomRequest("test-create-room", "desc", false);

        mockMvc.perform(post("/api/rooms")
                .header("Authorization", bearer(alice))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("test-create-room"))
            .andExpect(jsonPath("$.memberCount").value(1))
            .andExpect(jsonPath("$.createdByUsername").value("alice-cr"));
    }

    @Test
    void createRoom_duplicateName_returns409() throws Exception {
        User alice = createUser("alice-dup");
        createRoomAndReturnId(alice, "duplicate-name-room", false);

        CreateRoomRequest dup = new CreateRoomRequest("duplicate-name-room", "desc", false);
        mockMvc.perform(post("/api/rooms")
                .header("Authorization", bearer(alice))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(dup)))
            .andExpect(status().isConflict());
    }

    @Test
    void joinRoom_addsUserAndSecondAttempt409() throws Exception {
        User alice = createUser("alice-join");
        User bob = createUser("bob-join");
        Long roomId = createRoomAndReturnId(alice, "join-test-room", false);

        mockMvc.perform(post("/api/rooms/" + roomId + "/join")
                .header("Authorization", bearer(bob)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.memberCount").value(2));

        mockMvc.perform(post("/api/rooms/" + roomId + "/join")
                .header("Authorization", bearer(bob)))
            .andExpect(status().isConflict());
    }

    @Test
    void listPublicRooms_excludesPrivateRooms() throws Exception {
        User alice = createUser("alice-list");
        createRoomAndReturnId(alice, "pub-room-list", false);
        createRoomAndReturnId(alice, "priv-room-list", true);

        mockMvc.perform(get("/api/rooms").header("Authorization", bearer(alice)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.name=='pub-room-list')]").isNotEmpty())
            .andExpect(jsonPath("$[?(@.name=='priv-room-list')]").isEmpty());
    }

    @Test
    void getRoom_unknownId_returns404() throws Exception {
        User alice = createUser("alice-404");
        mockMvc.perform(get("/api/rooms/999999").header("Authorization", bearer(alice)))
            .andExpect(status().isNotFound());
    }

    @Test
    void myRooms_returnsOnlyRoomsUserIsMemberOf() throws Exception {
        User alice = createUser("alice-mine");
        User bob = createUser("bob-mine");
        createRoomAndReturnId(alice, "mine-room-test", false);

        mockMvc.perform(get("/api/rooms/mine").header("Authorization", bearer(bob)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(get("/api/rooms/mine").header("Authorization", bearer(alice)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].name").value("mine-room-test"));
    }
}