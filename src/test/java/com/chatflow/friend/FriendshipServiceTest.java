package com.chatflow.friend;

import com.chatflow.friend.dto.FriendResponse;
import com.chatflow.friend.dto.FriendshipSuggestionResponse;
import com.chatflow.user.User;
import com.chatflow.user.UserNotFoundException;
import com.chatflow.user.UserRepository;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import org.springframework.data.domain.PageImpl;

@ExtendWith(MockitoExtension.class)
class FriendshipServiceTest {

    @Mock private FriendshipRepository friendshipRepository;
    @Mock private UserRepository userRepository;

    private FriendshipService service;
    private User alice;
    private User bob;

    @BeforeEach
    void setUp() {
        service = new FriendshipService(friendshipRepository, userRepository);
        alice = new User(); alice.setId(1L); alice.setUsername("alice"); alice.setDisplayName("Alice"); alice.setPassword("$2a$h"); alice.setEmail("alice@x.com");
        bob = new User(); bob.setId(2L); bob.setUsername("bob"); bob.setDisplayName("Bob"); bob.setPassword("$2a$h"); bob.setEmail("bob@x.com");
    }

    @Test
    void addFriend_createsCanonicalPair() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(bob));
        when(friendshipRepository.existsByUserAIdAndUserBId(1L, 2L)).thenReturn(false);
        when(friendshipRepository.save(any(Friendship.class))).thenAnswer(inv -> inv.getArgument(0));

        FriendResponse resp = service.addFriend(alice, 2L);

        assertThat(resp.userId()).isEqualTo(2L);
        assertThat(resp.username()).isEqualTo("bob");

        var captor = org.mockito.ArgumentCaptor.forClass(Friendship.class);
        verify(friendshipRepository).save(captor.capture());
        assertThat(captor.getValue().getUserA().getId()).isEqualTo(1L);
        assertThat(captor.getValue().getUserB().getId()).isEqualTo(2L);
    }

    @Test
    void addFriend_canonicalisesReversedDirection() {
        // bob(id=2) tries to add alice(id=1) — should store (1, 2) same as alice->bob
        when(userRepository.findById(1L)).thenReturn(Optional.of(alice));
        when(friendshipRepository.existsByUserAIdAndUserBId(1L, 2L)).thenReturn(false);
        when(friendshipRepository.save(any(Friendship.class))).thenAnswer(inv -> inv.getArgument(0));

        service.addFriend(bob, 1L);

        var captor = org.mockito.ArgumentCaptor.forClass(Friendship.class);
        verify(friendshipRepository).save(captor.capture());
        assertThat(captor.getValue().getUserA().getId()).isEqualTo(1L);
        assertThat(captor.getValue().getUserB().getId()).isEqualTo(2L);
    }

    @Test
    void addFriend_idempotentWhenAlreadyFriends() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(bob));
        when(friendshipRepository.existsByUserAIdAndUserBId(1L, 2L)).thenReturn(true);

        FriendResponse resp = service.addFriend(alice, 2L);

        assertThat(resp.userId()).isEqualTo(2L);
        verify(friendshipRepository, never()).save(any());
    }

    @Test
    void addFriend_throwsOnSelf() {
        assertThatThrownBy(() -> service.addFriend(alice, 1L))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("yourself");
    }

    @Test
    void addFriend_throwsOnUnknownUser() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.addFriend(alice, 99L))
            .isInstanceOf(UserNotFoundException.class);
    }

    @Test
    void removeFriend_deletesCanonicalPair() {
        service.removeFriend(bob, 1L);  // reversed ids
        verify(friendshipRepository).deleteByUserAIdAndUserBId(1L, 2L);
    }

    @Test
    void listFriends_returnsOtherUsers() {
        Friendship f = new Friendship();
        f.setId(10L); f.setUserA(alice); f.setUserB(bob); f.setCreatedAt(Instant.now());
        when(friendshipRepository.findAllForUser(1L)).thenReturn(List.of(f));

        List<FriendResponse> friends = service.listFriends(alice);

        assertThat(friends).hasSize(1);
        assertThat(friends.get(0).username()).isEqualTo("bob");
    }

    @Test
    void areFriends_works() {
        when(friendshipRepository.existsByUserAIdAndUserBId(1L, 2L)).thenReturn(true);
        assertThat(service.areFriends(1L, 2L)).isTrue();
        assertThat(service.areFriends(2L, 1L)).isTrue();  // order irrelevant
    }

    @Test
    void getSuggestions_returnsFriendsOfFriendsByMutuals() {
        User carol = new User(); carol.setId(3L); carol.setUsername("carol"); carol.setDisplayName("Carol");
        carol.setPassword("$2a$h"); carol.setEmail("carol@x.com");
        User dave = new User(); dave.setId(4L); dave.setUsername("dave"); dave.setDisplayName("Dave");
        dave.setPassword("$2a$h"); dave.setEmail("dave@x.com");

        Friendship ab = new Friendship(); ab.setUserA(alice); ab.setUserB(bob);
        Friendship ac = new Friendship(); ac.setUserA(alice); ac.setUserB(carol);
        Friendship bd = new Friendship(); bd.setUserA(bob); bd.setUserB(dave);
        Friendship cd = new Friendship(); cd.setUserA(carol); cd.setUserB(dave);

        when(friendshipRepository.findFriendIdsForUser(1L)).thenReturn(java.util.Set.of(2L, 3L));
        when(friendshipRepository.findEdgesIncidentTo(java.util.Set.of(2L, 3L)))
            .thenReturn(List.of(ab, ac, bd, cd));
        when(userRepository.findAllById(List.of(4L))).thenReturn(List.of(dave));

        List<FriendshipSuggestionResponse> suggestions = service.getSuggestions(alice, 6);

        assertThat(suggestions).hasSize(1);
        assertThat(suggestions.get(0).userId()).isEqualTo(4L);
        assertThat(suggestions.get(0).mutualFriends()).isEqualTo(2);
        assertThat(suggestions.get(0).reason()).isEqualTo("2 mutual friends");
    }

    @Test
    void getSuggestions_coldStart_fallsBackToRecentUsers() {
        User dave = new User(); dave.setId(4L); dave.setUsername("dave"); dave.setDisplayName("Dave");
        dave.setPassword("$2a$h"); dave.setEmail("dave@x.com");

        when(friendshipRepository.findFriendIdsForUser(1L)).thenReturn(java.util.Set.of());
        when(userRepository.findRecentUsersExcludingSelf(eq(1L), any())).thenReturn(new PageImpl<>(List.of(dave)));

        List<FriendshipSuggestionResponse> suggestions = service.getSuggestions(alice, 6);

        assertThat(suggestions).hasSize(1);
        assertThat(suggestions.get(0).username()).isEqualTo("dave");
        assertThat(suggestions.get(0).mutualFriends()).isEqualTo(0);
        assertThat(suggestions.get(0).reason()).isEqualTo("New to ChatFlow");
    }

    @Test
    void getSuggestions_emptyGraph_returnsEmpty() {
        when(friendshipRepository.findFriendIdsForUser(1L)).thenReturn(java.util.Set.of(2L));
        when(friendshipRepository.findEdgesIncidentTo(java.util.Set.of(2L))).thenReturn(List.of());

        List<FriendshipSuggestionResponse> suggestions = service.getSuggestions(alice, 6);

        assertThat(suggestions).isEmpty();
    }
}