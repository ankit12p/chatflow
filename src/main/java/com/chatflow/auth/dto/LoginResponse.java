package com.chatflow.auth.dto;

import com.chatflow.user.User;

public record LoginResponse(
    String token,
    String tokenType,
    long expiresInMs,
    UserResponse user
) {
    public static LoginResponse of(String token, long expiresInMs, User user) {
        return new LoginResponse(token, "Bearer", expiresInMs, UserResponse.from(user));
    }
}