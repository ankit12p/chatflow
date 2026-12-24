package com.chatflow.message.dto;

public record TypingIndicator(
    Long roomId,
    String username,
    String displayName,
    boolean typing
) {}