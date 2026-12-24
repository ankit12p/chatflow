package com.chatflow.dm.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SendDmRequest(
    @NotBlank(message = "content is required")
    @Size(max = 2000, message = "message must be at most 2000 characters")
    String content
) {}