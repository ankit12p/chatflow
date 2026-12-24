package com.chatflow.friend;

import com.chatflow.user.User;
import com.chatflow.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.Set;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class FriendshipRepositoryTest {

    @Autowired private FriendshipRepository friendshipRepository;
    @Autowired private UserRepository userRepository;

    private User user(String username) {
        User u = new User();
        u.setUsername(username);
        u.setEmail(username + "@example.com");
        u.setPassword("$2a$h");
        u.setDisplayName(username);
        return userRepository.save(u);
    }

    private Friendship savePair(User a, User b) {
        Friendship f = new Friendship();
        f.setUserA(a.getId() < b.getId() ? a : b);
        f.setUserB(a.getId() < b.getId() ? b : a);
        return friendshipRepository.save(f);
    }

    @Test
    void saveAndFindPair() {
        User a = user("f-a");
        User b = user("f-b");
        savePair(a, b);

        assertThat(friendshipRepository.findAllForUser(a.getId())).hasSize(1);
        assertThat(friendshipRepository.findAllForUser(b.getId())).hasSize(1);
    }

    @Test
    void findFriendIdsForUser_returnsAllPartners() {
        User me = user("f-me");
        User bob = user("f-bob");
        User carol = user("f-carol");
        savePair(me, bob);
        savePair(carol, me);

        Set<Long> friendIds = friendshipRepository.findFriendIdsForUser(me.getId());

        assertThat(friendIds).containsExactlyInAnyOrder(bob.getId(), carol.getId());
    }

    @Test
    void existsByUserAIdAndUserBId_findsOnlyCanonicalDirection() {
        User a = user("fc-a");
        User b = user("fc-b");
        savePair(a, b);

        Long min = Math.min(a.getId(), b.getId());
        Long max = Math.max(a.getId(), b.getId());
        assertThat(friendshipRepository.existsByUserAIdAndUserBId(min, max)).isTrue();
        assertThat(friendshipRepository.existsByUserAIdAndUserBId(max, min)).isFalse();
    }

    @Test
    void findEdgesIncidentTo_returnsEdgesForGivenUserIds() {
        User alice = user("inc-a");
        User bob = user("inc-b");
        User carol = user("inc-c");
        User dave = user("inc-d");
        savePair(alice, bob);
        savePair(alice, carol);
        savePair(bob, dave);
        savePair(carol, dave);

        List<Friendship> edges = friendshipRepository.findEdgesIncidentTo(Set.of(bob.getId(), carol.getId()));

        assertThat(edges).hasSize(4);
    }
}