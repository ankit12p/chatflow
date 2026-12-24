package com.chatflow.room;

import com.chatflow.presence.OnlineUsersResponse;
import com.chatflow.presence.PresenceService;
import com.chatflow.room.dto.CreateRoomRequest;
import com.chatflow.room.dto.RoomMemberResponse;
import com.chatflow.room.dto.RoomResponse;
import com.chatflow.user.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/rooms")
@Tag(name = "Rooms", description = "Chat room management")
@SecurityRequirement(name = "bearerAuth")
public class RoomController {

    private final RoomService roomService;
    private final PresenceService presenceService;

    public RoomController(RoomService roomService, PresenceService presenceService) {
        this.roomService = roomService;
        this.presenceService = presenceService;
    }

    @PostMapping
    @Operation(summary = "Create a new chat room")
    public ResponseEntity<RoomResponse> createRoom(
        @Valid @RequestBody CreateRoomRequest request,
        @AuthenticationPrincipal User user
    ) {
        RoomResponse created = roomService.createRoom(request, user);
        return ResponseEntity.status(201).body(created);
    }

    @GetMapping
    @Operation(summary = "List all public rooms")
    public ResponseEntity<List<RoomResponse>> listPublicRooms() {
        return ResponseEntity.ok(roomService.listPublicRooms());
    }

    @GetMapping("/mine")
    @Operation(summary = "List rooms the current user is a member of")
    public ResponseEntity<List<RoomResponse>> myRooms(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(roomService.listMyRooms(user));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get room details by id")
    public ResponseEntity<RoomResponse> getRoom(@PathVariable Long id) {
        return ResponseEntity.ok(roomService.getRoom(id));
    }

    @PostMapping("/{id}/join")
    @Operation(summary = "Join a public room")
    public ResponseEntity<RoomResponse> joinRoom(
        @PathVariable Long id,
        @AuthenticationPrincipal User user
    ) {
        return ResponseEntity.ok(roomService.joinRoom(id, user));
    }

    @GetMapping("/{id}/members")
    @Operation(summary = "List members of a room")
    public ResponseEntity<List<RoomMemberResponse>> listMembers(@PathVariable Long id) {
        return ResponseEntity.ok(roomService.listMembers(id));
    }

    @GetMapping("/{id}/online")
    @Operation(summary = "Get usernames of users currently online in this room")
    public ResponseEntity<OnlineUsersResponse> getOnlineUsers(
        @PathVariable Long id,
        @AuthenticationPrincipal User user
    ) {
        Set<String> users = presenceService.getOnlineUsers(id, user);
        return ResponseEntity.ok(new OnlineUsersResponse(id, users.size(), users));
    }
}