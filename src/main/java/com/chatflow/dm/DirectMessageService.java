package com.chatflow.dm;

import com.chatflow.dm.dto.DmConversationResponse;
import com.chatflow.dm.dto.DmMessageResponse;
import com.chatflow.dm.dto.DmPageResponse;
import com.chatflow.user.User;
import com.chatflow.friend.FriendshipService;
import com.chatflow.friend.NotFriendsException;
import com.chatflow.user.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class DirectMessageService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int PREVIEW_MAX_LEN = 80;

    private final DirectMessageRepository dmRepo;
    private final UserRepository userRepo;
    private final FriendshipService friendshipService;
    private final SimpMessagingTemplate messagingTemplate;

    public DirectMessageService(
        DirectMessageRepository dmRepo,
        UserRepository userRepo,
        FriendshipService friendshipService,
        SimpMessagingTemplate messagingTemplate
    ) {
        this.dmRepo = dmRepo;
        this.userRepo = userRepo;
        this.friendshipService = friendshipService;
        this.messagingTemplate = messagingTemplate;
    }

    @Transactional
    public DmMessageResponse send(User sender, String recipientUsername, String content) {
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("Message content cannot be blank");
        }
        if (sender.getUsername().equals(recipientUsername)) {
            throw new IllegalArgumentException("Cannot send a DM to yourself");
        }

        User recipient = userRepo.findByUsername(recipientUsername)
            .orElseThrow(() -> new DmRecipientNotFoundException(recipientUsername));

        if (!friendshipService.areFriends(sender.getId(), recipient.getId())) {
            throw new NotFriendsException(recipientUsername);
        }

        DirectMessage dm = new DirectMessage();
        dm.setSender(sender);
        dm.setRecipient(recipient);
        dm.setContent(content.trim());

        DirectMessage saved = dmRepo.save(dm);
        DmMessageResponse response = DmMessageResponse.from(saved);

        // User destinations: Spring rewrites "/queue/dm" to a session-specific
        // queue destination per authenticated user. No other user can subscribe
        // to a named destination and intercept.
        messagingTemplate.convertAndSendToUser(sender.getUsername(), "/queue/dm", response);
        messagingTemplate.convertAndSendToUser(recipient.getUsername(), "/queue/dm", response);

        return response;
    }

    @Transactional(readOnly = true)
    public DmPageResponse getHistory(User me, String otherUsername, int page, int size) {
        User other = userRepo.findByUsername(otherUsername)
            .orElseThrow(() -> new DmRecipientNotFoundException(otherUsername));

        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), MAX_PAGE_SIZE);

        Page<DirectMessage> result = dmRepo.findBetween(
            me.getId(), other.getId(), PageRequest.of(safePage, safeSize));

        List<DmMessageResponse> content = result.getContent().stream()
            .map(DmMessageResponse::from)
            .toList();

        return new DmPageResponse(
            content,
            result.getNumber(),
            result.getSize(),
            result.getTotalElements(),
            result.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public List<DmConversationResponse> listConversations(User me) {
        List<DirectMessage> latestPerConv = dmRepo.findLatestPerConversation(me.getId());

        return latestPerConv.stream()
            .map(dm -> {
                boolean mine = dm.getSender().getId().equals(me.getId());
                User other = mine ? dm.getRecipient() : dm.getSender();
                String preview = dm.getContent();
                if (preview.length() > PREVIEW_MAX_LEN) {
                    preview = preview.substring(0, PREVIEW_MAX_LEN - 3) + "...";
                }
                return new DmConversationResponse(
                    other.getId(),
                    other.getUsername(),
                    other.getDisplayName(),
                    preview,
                    dm.getSentAt(),
                    mine
                );
            })
            .toList();
    }
}