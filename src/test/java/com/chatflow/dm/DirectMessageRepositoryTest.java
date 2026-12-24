package com.chatflow.dm;

import com.chatflow.user.User;
import com.chatflow.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class DirectMessageRepositoryTest {

    @Autowired private DirectMessageRepository dmRepo;
    @Autowired private UserRepository userRepo;

    private User user(String username) {
        User u = new User();
        u.setUsername(username);
        u.setEmail(username + "@example.com");
        u.setPassword("$2a$h");
        u.setDisplayName(username);
        return userRepo.save(u);
    }

    private DirectMessage send(User from, User to, String content) {
        DirectMessage dm = new DirectMessage();
        dm.setSender(from);
        dm.setRecipient(to);
        dm.setContent(content);
        return dmRepo.save(dm);
    }

    @Test
    void findBetween_returnsMessagesBothDirectionsOrderedNewestFirst() {
        User a = user("dm-a");
        User b = user("dm-b");
        send(a, b, "first from a");
        send(b, a, "reply from b");
        send(a, b, "second from a");

        Page<DirectMessage> page = dmRepo.findBetween(a.getId(), b.getId(), PageRequest.of(0, 10));

        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getContent().get(0).getContent()).isEqualTo("second from a");
        assertThat(page.getContent().get(2).getContent()).isEqualTo("first from a");
    }

    @Test
    void findLatestPerConversation_returnsOneMessagePerPartner() {
        User me = user("dm-me");
        User bob = user("dm-bob");
        User carol = user("dm-carol");

        send(me, bob, "to bob 1");
        send(me, bob, "to bob 2 (latest)");
        send(carol, me, "from carol");

        List<DirectMessage> latest = dmRepo.findLatestPerConversation(me.getId());

        assertThat(latest).hasSize(2);
        // Newest first: carol's message vs bob's latest — both sent at nearly same time; id DESC tiebreak
        assertThat(latest).anyMatch(dm -> dm.getSender().getUsername().equals("dm-carol"));
        assertThat(latest).anyMatch(dm -> dm.getRecipient().getUsername().equals("dm-bob")
            && dm.getContent().equals("to bob 2 (latest)"));
    }
}