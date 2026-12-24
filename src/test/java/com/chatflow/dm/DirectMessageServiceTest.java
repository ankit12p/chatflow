package com.chatflow.dm;

import com.chatflow.dm.dto.DmConversationResponse;
import com.chatflow.dm.dto.DmMessageResponse;
import com.chatflow.dm.dto.DmPageResponse;
import com.chatflow.friend.FriendshipService;
import com.chatflow.friend.NotFriendsException;
import com.chatflow.user.User;
import com.chatflow.user.UserRepository;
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
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DirectMessageServiceTest {

    @Mock private DirectMessageRepository dmRepo;
    @Mock private UserRepository userRepo;
    @Mock private FriendshipService friendshipService;
    @Mock private SimpMessagingTemplate messagingTemplate;

    private DirectMessageService dmService;
    private User alice;
    private User bob;

    @BeforeEach
    void setUp() {
        dmService = new DirectMessageService(dmRepo, userRepo, friendshipService, messagingTemplate);
        alice = new User();
        alice.setId(1L); alice.setUsername("alice"); alice.setEmail("alice@example.com");
        alice.setPassword("$2a$h"); alice.setDisplayName("Alice");
        bob = new User();
        bob.setId(2L); bob.setUsername("bob"); bob.setEmail("bob@example.com");
        bob.setPassword("$2a$h"); bob.setDisplayName("Bob");
    }

    private DirectMessage dm(Long id, User from, User to, String content) {
        DirectMessage m = new DirectMessage();
        m.setId(id); m.setSender(from); m.setRecipient(to);
        m.setContent(content); m.setSentAt(Instant.now());
        return m;
    }

    @Test
    void send_savesAndDeliversWhenFriends() {
        when(userRepo.findByUsername("bob")).thenReturn(Optional.of(bob));
        when(friendshipService.areFriends(1L, 2L)).thenReturn(true);
        when(dmRepo.save(any(DirectMessage.class))).thenAnswer(inv -> {
            DirectMessage m = inv.getArgument(0);
            m.setId(99L);
            m.setSentAt(Instant.now());
            return m;
        });

        DmMessageResponse response = dmService.send(alice, "bob", "  hello bob  ");

        assertThat(response.id()).isEqualTo(99L);
        assertThat(response.content()).isEqualTo("hello bob");

        ArgumentCaptor<String> userCaptor = ArgumentCaptor.forClass(String.class);
        verify(messagingTemplate, times(2))
            .convertAndSendToUser(userCaptor.capture(), eq("/queue/dm"), any(DmMessageResponse.class));
        assertThat(userCaptor.getAllValues()).containsExactlyInAnyOrder("alice", "bob");
    }

    @Test
    void send_throwsWhenNotFriends() {
        when(userRepo.findByUsername("bob")).thenReturn(Optional.of(bob));
        when(friendshipService.areFriends(1L, 2L)).thenReturn(false);

        assertThatThrownBy(() -> dmService.send(alice, "bob", "hi"))
            .isInstanceOf(NotFriendsException.class)
            .hasMessageContaining("bob");

        verify(dmRepo, never()).save(any());
        verify(messagingTemplate, never()).convertAndSendToUser(any(), any(), any());
    }

    @Test
    void send_rejectsSelfDm() {
        assertThatThrownBy(() -> dmService.send(alice, "alice", "hi"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("yourself");
    }

    @Test
    void send_rejectsBlankContent() {
        assertThatThrownBy(() -> dmService.send(alice, "bob", "   "))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("blank");
    }

    @Test
    void send_rejectsUnknownRecipient() {
        when(userRepo.findByUsername("ghost")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> dmService.send(alice, "ghost", "hi"))
            .isInstanceOf(DmRecipientNotFoundException.class);
    }

    @Test
    void getHistory_returnsPaginatedBetween() {
        when(userRepo.findByUsername("bob")).thenReturn(Optional.of(bob));
        Page<DirectMessage> page = new PageImpl<>(
            List.of(dm(2L, bob, alice, "hi back"), dm(1L, alice, bob, "hi")),
            PageRequest.of(0, 50), 2);
        when(dmRepo.findBetween(eq(1L), eq(2L), any())).thenReturn(page);

        DmPageResponse response = dmService.getHistory(alice, "bob", 0, 50);

        assertThat(response.content()).hasSize(2);
        assertThat(response.content().get(0).content()).isEqualTo("hi back");
    }

    @Test
    void listConversations_groupsByPartnerAndMarksSender() {
        User carol = new User();
        carol.setId(3L); carol.setUsername("carol"); carol.setEmail("carol@example.com");
        carol.setPassword("$2a$h"); carol.setDisplayName("Carol");

        DirectMessage convBob = dm(10L, alice, bob, "hey bob");
        DirectMessage convCarol = dm(11L, carol, alice, "hey alice");
        when(dmRepo.findLatestPerConversation(1L)).thenReturn(List.of(convCarol, convBob));

        List<DmConversationResponse> convs = dmService.listConversations(alice);

        assertThat(convs).hasSize(2);
        assertThat(convs.get(0).username()).isEqualTo("carol");
        assertThat(convs.get(0).iSentLastMessage()).isFalse();
        assertThat(convs.get(1).username()).isEqualTo("bob");
        assertThat(convs.get(1).iSentLastMessage()).isTrue();
    }
}