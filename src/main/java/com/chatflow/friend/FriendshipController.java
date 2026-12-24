package com.chatflow.friend;

import com.chatflow.friend.dto.FriendResponse;
import com.chatflow.friend.dto.FriendshipSuggestionResponse;
import com.chatflow.user.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/friends")
@Tag(name = "Friends", description = "Friend management (bidirectional contacts)")
@SecurityRequirement(name = "bearerAuth")
public class FriendshipController {

    private final FriendshipService friendshipService;

    public FriendshipController(FriendshipService friendshipService) {
        this.friendshipService = friendshipService;
    }

    @PostMapping("/{userId}")
    @Operation(summary = "Add a friend (bidirectional, idempotent)")
    public FriendResponse addFriend(
        @PathVariable Long userId,
        @AuthenticationPrincipal User me
    ) {
        return friendshipService.addFriend(me, userId);
    }

    @DeleteMapping("/{userId}")
    @Operation(summary = "Remove a friend (idempotent)")
    public ResponseEntity<Void> removeFriend(
        @PathVariable Long userId,
        @AuthenticationPrincipal User me
    ) {
        friendshipService.removeFriend(me, userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping
    @Operation(summary = "List my friends")
    public List<FriendResponse> listFriends(@AuthenticationPrincipal User me) {
        return friendshipService.listFriends(me);
    }

    @GetMapping("/suggestions")
    @Operation(summary = "People you may know — based on mutual friends")
    public List<FriendshipSuggestionResponse> suggestions(
        @RequestParam(defaultValue = "6") int limit,
        @AuthenticationPrincipal User me
    ) {
        return friendshipService.getSuggestions(me, limit);
    }
}