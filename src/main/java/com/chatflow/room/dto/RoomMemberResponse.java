package com.chatflow.room.dto;

import com.chatflow.room.RoomMember;

import java.time.Instant;

public record RoomMemberResponse(
    Long userId,
    String username,
    String displayName,
    String role,
    Instant joinedAt
) {
    public static RoomMemberResponse from(RoomMember member) {
        return new RoomMemberResponse(
            member.getUser().getId(),
            member.getUser().getUsername(),
            member.getUser().getDisplayName(),
            member.getRole().name(),
            member.getJoinedAt()
        );
    }
}