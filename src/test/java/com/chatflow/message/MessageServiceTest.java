package com.chatflow.message;

import com.chatflow.message.dto.MessagePageResponse;
import com.chatflow.message.dto.MessageResponse;
import com.chatflow.room.ChatRoom;
import com.chatflow.room.ChatRoomRepository;
import com.chatflow.room.NotRoomMemberException;
import com.chatflow.room.PrivateRoomJoinException;
import com.chatflow.room.RoomMemberRepository;
import com.chatflow.room.RoomNotFoundException;
import com.chatflow.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MessageServiceTest {

    @Mock private MessageRepository messageRepository;
    @Mock private ChatRoomRepository chatRoomRepository;
    @Mock private RoomMemberRepository roomMemberRepository;
    @Mock private SimpMessagingTemplate messagingTemplate;

    private MessageService messageService;
    private User alice;
    private User bob;
    private ChatRoom publicRoom;
    private ChatRoom privateRoom;

    @BeforeEach
    void setUp() {
        messageService = new MessageService(messageRepository, chatRoomRepository, roomMemberRepository, messagingTemplate);

        alice = new User();
        alice.setId(1L);
        alice.setUsername("alice");
        alice.setEmail("alice@example.com");
        alice.setPassword("$2a$h");
        alice.setDisplayName("Alice");

        bob = new User();
        bob.setId(2L);
        bob.setUsername("bob");
        bob.setEmail("bob@example.com");
        bob.setPassword("$2a$h");
        bob.setDisplayName("Bob");

        publicRoom = new ChatRoom();
        publicRoom.setId(10L);
        publicRoom.setName("pub");
        publicRoom.setPrivate(false);
        publicRoom.setCreatedBy(alice);
        publicRoom.setCreatedAt(Instant.now());
        publicRoom.setUpdatedAt(Instant.now());

        privateRoom = new ChatRoom();
        privateRoom.setId(20L);
        privateRoom.setName("priv");
        privateRoom.setPrivate(true);
        privateRoom.setCreatedBy(alice);
        privateRoom.setCreatedAt(Instant.now());
        privateRoom.setUpdatedAt(Instant.now());
    }

    private Message makeMessage(Long id, String content) {
        Message m = new Message();
        m.setId(id);
        m.setRoom(publicRoom);
        m.setSender(alice);
        m.setContent(content);
        m.setSentAt(Instant.now());
        return m;
    }

    // ---------- history tests ----------

    @Test
    void getRoomHistory_publicRoom_anyUserCanRead() {
        when(chatRoomRepository.findById(10L)).thenReturn(Optional.of(publicRoom));
        Page<Message> page = new PageImpl<>(List.of(makeMessage(1L, "hi")), PageRequest.of(0, 20), 1);
        when(messageRepository.findByRoomOrderBySentAtDescIdDesc(eq(publicRoom), any())).thenReturn(page);

        MessagePageResponse response = messageService.getRoomHistory(10L, bob, 0, 20);

        assertThat(response.content()).hasSize(1);
        assertThat(response.content().get(0).content()).isEqualTo("hi");
        assertThat(response.totalElements()).isEqualTo(1);
    }

    @Test
    void getRoomHistory_privateRoom_memberCanRead() {
        when(chatRoomRepository.findById(20L)).thenReturn(Optional.of(privateRoom));
        when(roomMemberRepository.existsByRoomAndUser(privateRoom, alice)).thenReturn(true);
        Page<Message> page = new PageImpl<>(List.of(), PageRequest.of(0, 20), 0);
        when(messageRepository.findByRoomOrderBySentAtDescIdDesc(eq(privateRoom), any())).thenReturn(page);

        MessagePageResponse response = messageService.getRoomHistory(20L, alice, 0, 20);

        assertThat(response.content()).isEmpty();
    }

    @Test
    void getRoomHistory_privateRoom_nonMemberRejected() {
        when(chatRoomRepository.findById(20L)).thenReturn(Optional.of(privateRoom));
        when(roomMemberRepository.existsByRoomAndUser(privateRoom, bob)).thenReturn(false);

        assertThatThrownBy(() -> messageService.getRoomHistory(20L, bob, 0, 20))
            .isInstanceOf(PrivateRoomJoinException.class);
    }

    @Test
    void getRoomHistory_roomNotFound() {
        when(chatRoomRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> messageService.getRoomHistory(99L, alice, 0, 20))
            .isInstanceOf(RoomNotFoundException.class)
            .hasMessageContaining("99");
    }

    @Test
    void getRoomHistory_capsSizeAt100() {
        when(chatRoomRepository.findById(10L)).thenReturn(Optional.of(publicRoom));
        Page<Message> page = new PageImpl<>(List.of(), PageRequest.of(0, 100), 0);
        when(messageRepository.findByRoomOrderBySentAtDescIdDesc(eq(publicRoom), any())).thenReturn(page);

        MessagePageResponse response = messageService.getRoomHistory(10L, bob, 0, 500);

        assertThat(response.size()).isEqualTo(100);
    }

    // ---------- send tests ----------

    @Test
    void sendMessage_savesAndBroadcasts() {
        when(chatRoomRepository.findById(10L)).thenReturn(Optional.of(publicRoom));
        when(roomMemberRepository.existsByRoomAndUser(publicRoom, alice)).thenReturn(true);
        when(messageRepository.save(any(Message.class))).thenAnswer(inv -> {
            Message m = inv.getArgument(0);
            m.setId(99L);
            m.setSentAt(Instant.now());
            return m;
        });

        MessageResponse response = messageService.sendMessage(10L, alice, "  hello world  ");

        assertThat(response.id()).isEqualTo(99L);
        assertThat(response.content()).isEqualTo("hello world");
        assertThat(response.senderUsername()).isEqualTo("alice");
        assertThat(response.roomId()).isEqualTo(10L);

        ArgumentCaptor<MessageResponse> captor = ArgumentCaptor.forClass(MessageResponse.class);
        verify(messagingTemplate).convertAndSend(eq("/topic/room.10"), captor.capture());
        assertThat(captor.getValue().content()).isEqualTo("hello world");
    }

    @Test
    void sendMessage_nonMemberRejected() {
        when(chatRoomRepository.findById(10L)).thenReturn(Optional.of(publicRoom));
        when(roomMemberRepository.existsByRoomAndUser(publicRoom, bob)).thenReturn(false);

        assertThatThrownBy(() -> messageService.sendMessage(10L, bob, "hi"))
            .isInstanceOf(NotRoomMemberException.class)
            .hasMessageContaining("bob");
    }

    @Test
    void sendMessage_roomNotFound() {
        when(chatRoomRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> messageService.sendMessage(99L, alice, "hi"))
            .isInstanceOf(RoomNotFoundException.class);
    }

    @Test
    void sendMessage_blankContentRejected() {
        assertThatThrownBy(() -> messageService.sendMessage(10L, alice, "   "))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("blank");
    }
}