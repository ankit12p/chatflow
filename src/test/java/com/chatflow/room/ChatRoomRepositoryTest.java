package com.chatflow.room;

import com.chatflow.user.User;
import com.chatflow.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class ChatRoomRepositoryTest {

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

    @Test
    void savesAndFindsRoomByName() {
        User owner = createUser("room-owner-a", "room-owner-a@example.com");
        ChatRoom room = new ChatRoom();
        room.setName("general");
        room.setDescription("The general chat");
        room.setCreatedBy(owner);

        ChatRoom saved = chatRoomRepository.save(room);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.isPrivate()).isFalse();
        assertThat(chatRoomRepository.findByName("general")).isPresent();
        assertThat(chatRoomRepository.existsByName("general")).isTrue();
    }

    @Test
    void findAllByOrderByCreatedAtDesc_returnsNewestFirst() throws InterruptedException {
        User owner = createUser("room-owner-b", "room-owner-b@example.com");
        ChatRoom r1 = new ChatRoom(); r1.setName("first"); r1.setCreatedBy(owner);
        chatRoomRepository.save(r1);
        Thread.sleep(10);
        ChatRoom r2 = new ChatRoom(); r2.setName("second"); r2.setCreatedBy(owner);
        chatRoomRepository.save(r2);

        List<ChatRoom> rooms = chatRoomRepository.findAllByOrderByCreatedAtDesc();

        assertThat(rooms).hasSize(2);
        assertThat(rooms.get(0).getName()).isEqualTo("second");
    }
}