package com.chatflow.message;

import com.chatflow.message.dto.SendMessageRequest;
import com.chatflow.message.dto.TypingIndicator;
import com.chatflow.message.dto.TypingRequest;
import com.chatflow.user.User;
import com.chatflow.user.UserRepository;
import jakarta.validation.Valid;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

import java.security.Principal;

@Controller
public class ChatWebSocketController {

    private final MessageService messageService;
    private final UserRepository userRepository;
    private final SimpMessagingTemplate messagingTemplate;

    public ChatWebSocketController(
        MessageService messageService,
        UserRepository userRepository,
        SimpMessagingTemplate messagingTemplate
    ) {
        this.messageService = messageService;
        this.userRepository = userRepository;
        this.messagingTemplate = messagingTemplate;
    }

    @MessageMapping("/rooms/{roomId}/send")
    public void handleSend(
        @DestinationVariable Long roomId,
        @Valid @Payload SendMessageRequest request,
        Principal principal
    ) {
        if (principal == null) {
            throw new IllegalStateException("Principal is required to send messages");
        }
        User sender = userRepository.findByUsername(principal.getName())
            .orElseThrow(() -> new IllegalStateException("Sender not found: " + principal.getName()));
        messageService.sendMessage(roomId, sender, request.content());
    }

    /**
     * Typing indicator broadcast.
     *
     * No membership check — deliberate. sendMessage already enforces membership
     * for actual messages; typing is a low-stakes UX signal, and a non-member
     * would have to know the roomId to target the topic at all. Skipping the DB
     * check keeps this handler cheap (typing events are high-frequency).
     */
    @MessageMapping("/rooms/{roomId}/typing")
    public void handleTyping(
        @DestinationVariable Long roomId,
        @Valid @Payload TypingRequest request,
        Principal principal
    ) {
        if (principal == null) return;
        User sender = userRepository.findByUsername(principal.getName()).orElse(null);
        if (sender == null) return;

        TypingIndicator indicator = new TypingIndicator(
            roomId,
            sender.getUsername(),
            sender.getDisplayName(),
            Boolean.TRUE.equals(request.typing())
        );
        messagingTemplate.convertAndSend("/topic/room." + roomId + ".typing", indicator);
    }
}