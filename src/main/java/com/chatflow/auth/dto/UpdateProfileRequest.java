package com.chatflow.auth.dto;

import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
    @Size(min = 1, max = 100, message = "displayName must be 1-100 characters")
    String displayName,

    @Size(max = 500, message = "avatarUrl must be at most 500 characters")
    String avatarUrl
) {}