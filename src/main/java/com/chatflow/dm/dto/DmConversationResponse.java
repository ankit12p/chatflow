package com.chatflow.dm.dto;

import java.time.Instant;

public record DmConversationResponse(
    Long userId,
    String username,
    String displayName,
    String lastMessagePreview,
    Instant lastMessageAt,
    boolean iSentLastMessage
) {}