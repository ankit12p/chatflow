package com.chatflow.dm;

import com.chatflow.dm.dto.SendDmRequest;
import com.chatflow.user.User;
import com.chatflow.user.UserRepository;
import jakarta.validation.Valid;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Controller;

import java.security.Principal;

@Controller
public class DmWebSocketController {

    private final DirectMessageService dmService;
    private final UserRepository userRepository;

    public DmWebSocketController(DirectMessageService dmService, UserRepository userRepository) {
        this.dmService = dmService;
        this.userRepository = userRepository;
    }

    @MessageMapping("/dm/{username}/send")
    public void handleDm(
        @DestinationVariable String username,
        @Valid @Payload SendDmRequest request,
        Principal principal
    ) {
        if (principal == null) {
            throw new IllegalStateException("Principal is required to send DMs");
        }
        User sender = userRepository.findByUsername(principal.getName())
            .orElseThrow(() -> new IllegalStateException("Sender not found: " + principal.getName()));
        dmService.send(sender, username, request.content());
    }
}