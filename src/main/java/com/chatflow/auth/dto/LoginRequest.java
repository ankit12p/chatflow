package com.chatflow.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
    @NotBlank(message = "username or email is required")
    String usernameOrEmail,

    @NotBlank(message = "password is required")
    @Size(max = 100)
    String password
) {}