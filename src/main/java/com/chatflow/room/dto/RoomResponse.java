package com.chatflow.room.dto;

import com.chatflow.room.ChatRoom;

import java.time.Instant;

public record RoomResponse(
    Long id,
    String name,
    String description,
    boolean isPrivate,
    Long createdById,
    String createdByUsername,
    Instant createdAt,
    long memberCount
) {
    public static RoomResponse from(ChatRoom room, long memberCount) {
        return new RoomResponse(
            room.getId(),
            room.getName(),
            room.getDescription(),
            room.isPrivate(),
            room.getCreatedBy().getId(),
            room.getCreatedBy().getUsername(),
            room.getCreatedAt(),
            memberCount
        );
    }
}