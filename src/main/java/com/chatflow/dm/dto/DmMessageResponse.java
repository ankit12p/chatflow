package com.chatflow.dm.dto;

import com.chatflow.dm.DirectMessage;

import java.time.Instant;

public record DmMessageResponse(
    Long id,
    Long senderId,
    String senderUsername,
    String senderDisplayName,
    Long recipientId,
    String recipientUsername,
    String recipientDisplayName,
    String content,
    Instant sentAt
) {
    public static DmMessageResponse from(DirectMessage dm) {
        return new DmMessageResponse(
            dm.getId(),
            dm.getSender().getId(),
            dm.getSender().getUsername(),
            dm.getSender().getDisplayName(),
            dm.getRecipient().getId(),
            dm.getRecipient().getUsername(),
            dm.getRecipient().getDisplayName(),
            dm.getContent(),
            dm.getSentAt()
        );
    }
}