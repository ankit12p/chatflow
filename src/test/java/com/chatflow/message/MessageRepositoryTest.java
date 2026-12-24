package com.chatflow.message;

import com.chatflow.room.ChatRoom;
import com.chatflow.room.ChatRoomRepository;
import com.chatflow.user.User;
import com.chatflow.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class MessageRepositoryTest {

    @Autowired private MessageRepository messageRepository;
    @Autowired private ChatRoomRepository chatRoomRepository;
    @Autowired private UserRepository userRepository;

    private User createUser(String username) {
        User u = new User();
        u.setUsername(username);
        u.setEmail(username + "@example.com");
        u.setPassword("$2a$h");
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
    void savesAndPagesMessagesByRoom() {
        User alice = createUser("msg-alice");
        ChatRoom room = createRoom("msg-room", alice);

        for (int i = 1; i <= 5; i++) {
            Message m = new Message();
            m.setRoom(room);
            m.setSender(alice);
            m.setContent("message " + i);
            messageRepository.save(m);
        }

        Page<Message> page0 = messageRepository.findByRoomOrderBySentAtDescIdDesc(
            room, PageRequest.of(0, 3));

        assertThat(page0.getTotalElements()).isEqualTo(5);
        assertThat(page0.getTotalPages()).isEqualTo(2);
        assertThat(page0.getContent()).hasSize(3);
        assertThat(page0.getContent().get(0).getContent()).isEqualTo("message 5");
    }

    @Test
    void countByRoom_returnsCorrectCount() {
        User alice = createUser("count-alice");
        ChatRoom room = createRoom("count-room", alice);

        Message m1 = new Message(); m1.setRoom(room); m1.setSender(alice); m1.setContent("a");
        Message m2 = new Message(); m2.setRoom(room); m2.setSender(alice); m2.setContent("b");
        messageRepository.save(m1);
        messageRepository.save(m2);

        assertThat(messageRepository.countByRoom(room)).isEqualTo(2);
    }
}