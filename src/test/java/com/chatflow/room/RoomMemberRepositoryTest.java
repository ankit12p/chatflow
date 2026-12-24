package com.chatflow.room;

import com.chatflow.user.User;
import com.chatflow.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class RoomMemberRepositoryTest {

    @Autowired private RoomMemberRepository roomMemberRepository;
    @Autowired private ChatRoomRepository chatRoomRepository;
    @Autowired private UserRepository userRepository;

    private User createUser(String username, String email) {
        User u = new User();
        u.setUsername(username);
        u.setEmail(email);
        u.setPassword("$2a$hashed");
        u.setDisplayName(username);
        return userRepository.save(u);
    }

    private ChatRoom createRoom(String name, User owner) {
        ChatRoom r = new ChatRoom();
        r.setName(name);
        r.setCreatedBy(owner);
        return chatRoomRepository.save(r);
    }

    @Test
    void savesAndFindsRoomMember() {
        User owner = createUser("room-owner-c", "room-owner-c@example.com");
        ChatRoom room = createRoom("test-room", owner);

        RoomMember member = new RoomMember();
        member.setRoom(room);
        member.setUser(owner);
        member.setRole(RoomRole.OWNER);

        RoomMember saved = roomMemberRepository.save(member);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getJoinedAt()).isNotNull();
        assertThat(saved.getRole()).isEqualTo(RoomRole.OWNER);
        assertThat(roomMemberRepository.findByRoomAndUser(room, owner)).isPresent();
        assertThat(roomMemberRepository.existsByRoomAndUser(room, owner)).isTrue();
        assertThat(roomMemberRepository.countByRoom(room)).isEqualTo(1);
    }

    @Test
    void findByUser_returnsAllRoomsForUser() {
        User user = createUser("multi-room-user", "multi@example.com");
        ChatRoom room1 = createRoom("room-a", user);
        ChatRoom room2 = createRoom("room-b", user);

        RoomMember m1 = new RoomMember(); m1.setRoom(room1); m1.setUser(user); m1.setRole(RoomRole.OWNER);
        RoomMember m2 = new RoomMember(); m2.setRoom(room2); m2.setUser(user); m2.setRole(RoomRole.MEMBER);
        roomMemberRepository.save(m1);
        roomMemberRepository.save(m2);

        assertThat(roomMemberRepository.findByUser(user)).hasSize(2);
    }
}