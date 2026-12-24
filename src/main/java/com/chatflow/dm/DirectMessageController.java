package com.chatflow.dm;

import com.chatflow.dm.dto.DmConversationResponse;
import com.chatflow.dm.dto.DmPageResponse;
import com.chatflow.user.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/dm")
@Tag(name = "Direct Messages", description = "1-to-1 private chats")
@SecurityRequirement(name = "bearerAuth")
public class DirectMessageController {

    private final DirectMessageService dmService;

    public DirectMessageController(DirectMessageService dmService) {
        this.dmService = dmService;
    }

    @GetMapping("/conversations")
    @Operation(summary = "List DM conversations for the current user (newest first)")
    public List<DmConversationResponse> conversations(@AuthenticationPrincipal User user) {
        return dmService.listConversations(user);
    }

    @GetMapping("/{username}/messages")
    @Operation(summary = "Get paginated DM history with a given user (newest first)")
    public DmPageResponse history(
        @PathVariable String username,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size,
        @AuthenticationPrincipal User user
    ) {
        return dmService.getHistory(user, username, page, size);
    }
}