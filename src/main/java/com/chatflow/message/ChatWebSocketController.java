package com.chatflow.message;

import com.chatflow.message.dto.SendMessageRequest;
import com.chatflow.user.User;
import com.chatflow.user.UserRepository;
import jakarta.validation.Valid;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Controller;

import java.security.Principal;

@Controller
public class ChatWebSocketController {

    private final MessageService messageService;
    private final UserRepository userRepository;

    public ChatWebSocketController(MessageService messageService, UserRepository userRepository) {
        this.messageService = messageService;
        this.userRepository = userRepository;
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
}