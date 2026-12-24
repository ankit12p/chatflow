package com.chatflow.message.dto;

import jakarta.validation.constraints.NotNull;

public record TypingRequest(@NotNull Boolean typing) {}