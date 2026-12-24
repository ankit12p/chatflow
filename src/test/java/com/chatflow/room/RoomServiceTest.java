package com.chatflow.room;

import com.chatflow.room.dto.CreateRoomRequest;
import com.chatflow.room.dto.RoomMemberResponse;
import com.chatflow.room.dto.RoomResponse;
import com.chatflow.user.User;
import com.chatflow.message.MessageRepository;
import com.chatflow.user.UserRepository;
import com.chatflow.user.UserNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RoomServiceTest {

    @Mock private ChatRoomRepository chatRoomRepository;
    @Mock private RoomMemberRepository roomMemberRepository;
    @Mock private MessageRepository messageRepository;
    @Mock private UserRepository userRepository;

    private RoomService roomService;
    private User alice;
    private User bob;

    @BeforeEach
    void setUp() {
        roomService = new RoomService(chatRoomRepository, roomMemberRepository, messageRepository, userRepository);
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
    }

    private ChatRoom makeRoom(String name, User owner, boolean priv) {
        ChatRoom r = new ChatRoom();
        r.setId(10L);
        r.setName(name);
        r.setPrivate(priv);
        r.setCreatedBy(owner);
        r.setCreatedAt(Instant.now());
        r.setUpdatedAt(Instant.now());
        return r;
    }

    @Test
    void createRoom_savesRoomAndOwnerMember() {
        CreateRoomRequest req = new CreateRoomRequest("general", "General chat", false);
        when(chatRoomRepository.existsByName("general")).thenReturn(false);
        when(chatRoomRepository.save(any(ChatRoom.class))).thenAnswer(inv -> {
            ChatRoom r = inv.getArgument(0);
            r.setId(10L);
            r.setCreatedAt(Instant.now());
            r.setUpdatedAt(Instant.now());
            return r;
        });

        RoomResponse response = roomService.createRoom(req, alice);

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.name()).isEqualTo("general");
        assertThat(response.memberCount()).isEqualTo(1L);
        assertThat(response.createdByUsername()).isEqualTo("alice");
        verify(roomMemberRepository).save(any(RoomMember.class));
    }

    @Test
    void createRoom_throwsOnDuplicateName() {
        CreateRoomRequest req = new CreateRoomRequest("general", null, false);
        when(chatRoomRepository.existsByName("general")).thenReturn(true);

        assertThatThrownBy(() -> roomService.createRoom(req, alice))
            .isInstanceOf(RoomNameTakenException.class)
            .hasMessageContaining("general");
    }

    @Test
    void joinRoom_addsNewMemberAndReturnsCount() {
        ChatRoom room = makeRoom("general", alice, false);
        when(chatRoomRepository.findById(10L)).thenReturn(Optional.of(room));
        when(roomMemberRepository.existsByRoomAndUser(room, bob)).thenReturn(false);
        when(roomMemberRepository.countByRoom(room)).thenReturn(2L);

        RoomResponse response = roomService.joinRoom(10L, bob);

        assertThat(response.memberCount()).isEqualTo(2L);
        verify(roomMemberRepository).save(any(RoomMember.class));
    }

    @Test
    void joinRoom_throwsIfAlreadyMember() {
        ChatRoom room = makeRoom("general", alice, false);
        when(chatRoomRepository.findById(10L)).thenReturn(Optional.of(room));
        when(roomMemberRepository.existsByRoomAndUser(room, bob)).thenReturn(true);

        assertThatThrownBy(() -> roomService.joinRoom(10L, bob))
            .isInstanceOf(AlreadyMemberException.class)
            .hasMessageContaining("bob");
    }

    @Test
    void joinRoom_throwsIfPrivate() {
        ChatRoom room = makeRoom("secret", alice, true);
        when(chatRoomRepository.findById(10L)).thenReturn(Optional.of(room));
        when(roomMemberRepository.existsByRoomAndUser(room, bob)).thenReturn(false);

        assertThatThrownBy(() -> roomService.joinRoom(10L, bob))
            .isInstanceOf(PrivateRoomJoinException.class)
            .hasMessageContaining("10");
    }

    @Test
    void joinRoom_throwsIfRoomNotFound() {
        when(chatRoomRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> roomService.joinRoom(99L, bob))
            .isInstanceOf(RoomNotFoundException.class)
            .hasMessageContaining("99");
    }

    @Test
    void listMembers_returnsMembersWithUserInfo() {
        ChatRoom room = makeRoom("general", alice, false);
        when(chatRoomRepository.findById(10L)).thenReturn(Optional.of(room));
        RoomMember ownerMember = new RoomMember();
        ownerMember.setRoom(room);
        ownerMember.setUser(alice);
        ownerMember.setRole(RoomRole.OWNER);
        ownerMember.setJoinedAt(Instant.now());
        when(roomMemberRepository.findByRoom(room)).thenReturn(List.of(ownerMember));

        List<RoomMemberResponse> members = roomService.listMembers(10L);

        assertThat(members).hasSize(1);
        assertThat(members.get(0).username()).isEqualTo("alice");
        assertThat(members.get(0).role()).isEqualTo("OWNER");
    }

    @Test
    void deleteRoom_ownerDeletes() {
        ChatRoom room = makeRoom("del-room", alice, false);
        when(chatRoomRepository.findById(10L)).thenReturn(Optional.of(room));

        roomService.deleteRoom(10L, alice);

        verify(messageRepository).deleteByRoom(room);
        verify(roomMemberRepository).deleteByRoom(room);
        verify(chatRoomRepository).delete(room);
    }

    @Test
    void deleteRoom_nonOwnerRejected() {
        ChatRoom room = makeRoom("del-room-2", alice, false);
        when(chatRoomRepository.findById(10L)).thenReturn(Optional.of(room));

        assertThatThrownBy(() -> roomService.deleteRoom(10L, bob))
            .isInstanceOf(NotRoomOwnerException.class);
    }

    @Test
    void addMember_ownerAddsNewUser() {
        ChatRoom room = makeRoom("add-room", alice, true);
        when(chatRoomRepository.findById(10L)).thenReturn(Optional.of(room));
        when(userRepository.findById(2L)).thenReturn(Optional.of(bob));
        when(roomMemberRepository.findByRoomAndUser(room, bob)).thenReturn(Optional.empty());
        when(roomMemberRepository.save(any(RoomMember.class))).thenAnswer(inv -> {
            RoomMember m = inv.getArgument(0);
            m.setId(99L);
            m.setJoinedAt(Instant.now());
            return m;
        });

        RoomMemberResponse resp = roomService.addMember(10L, 2L, alice);

        assertThat(resp.userId()).isEqualTo(2L);
        assertThat(resp.role()).isEqualTo("MEMBER");
        verify(roomMemberRepository).save(any(RoomMember.class));
    }

    @Test
    void addMember_idempotentWhenAlreadyMember() {
        ChatRoom room = makeRoom("add-idem-room", alice, false);
        RoomMember existing = new RoomMember();
        existing.setId(5L); existing.setRoom(room); existing.setUser(bob); existing.setRole(RoomRole.MEMBER); existing.setJoinedAt(Instant.now());
        when(chatRoomRepository.findById(10L)).thenReturn(Optional.of(room));
        when(userRepository.findById(2L)).thenReturn(Optional.of(bob));
        when(roomMemberRepository.findByRoomAndUser(room, bob)).thenReturn(Optional.of(existing));

        RoomMemberResponse resp = roomService.addMember(10L, 2L, alice);

        assertThat(resp.userId()).isEqualTo(2L);
        verify(roomMemberRepository, never()).save(any());
    }

    @Test
    void addMember_nonOwnerRejected() {
        ChatRoom room = makeRoom("add-rej-room", alice, true);
        when(chatRoomRepository.findById(10L)).thenReturn(Optional.of(room));

        assertThatThrownBy(() -> roomService.addMember(10L, 3L, bob))
            .isInstanceOf(NotRoomOwnerException.class);
    }

    @Test
    void removeMember_ownerRemovesNonOwner() {
        ChatRoom room = makeRoom("rm-room", alice, true);
        when(chatRoomRepository.findById(10L)).thenReturn(Optional.of(room));
        when(userRepository.findById(2L)).thenReturn(Optional.of(bob));

        roomService.removeMember(10L, 2L, alice);

        verify(roomMemberRepository).deleteByRoomAndUser(room, bob);
    }

    @Test
    void removeMember_cannotRemoveOwner() {
        ChatRoom room = makeRoom("rm-owner-room", alice, true);
        when(chatRoomRepository.findById(10L)).thenReturn(Optional.of(room));

        assertThatThrownBy(() -> roomService.removeMember(10L, 1L, alice))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("owner");
    }

    @Test
    void leaveRoom_nonOwnerLeaves() {
        ChatRoom room = makeRoom("leave-room", alice, false);
        when(chatRoomRepository.findById(10L)).thenReturn(Optional.of(room));

        roomService.leaveRoom(10L, bob);

        verify(roomMemberRepository).deleteByRoomAndUser(room, bob);
    }

    @Test
    void leaveRoom_ownerCannotLeave() {
        ChatRoom room = makeRoom("leave-owner-room", alice, false);
        when(chatRoomRepository.findById(10L)).thenReturn(Optional.of(room));

        assertThatThrownBy(() -> roomService.leaveRoom(10L, alice))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("owner");
    }
}