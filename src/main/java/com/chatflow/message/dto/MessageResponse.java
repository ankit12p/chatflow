package com.chatflow.message.dto;

import com.chatflow.message.Message;

import java.time.Instant;

public record MessageResponse(
    Long id,
    Long roomId,
    Long senderId,
    String senderUsername,
    String senderDisplayName,
    String content,
    Instant sentAt
) {
    public static MessageResponse from(Message m) {
        return new MessageResponse(
            m.getId(),
            m.getRoom().getId(),
            m.getSender().getId(),
            m.getSender().getUsername(),
            m.getSender().getDisplayName(),
            m.getContent(),
            m.getSentAt()
        );
    }
}