package com.chatflow.friend.dto;

import com.chatflow.user.User;

public record FriendResponse(
    Long userId,
    String username,
    String displayName,
    String avatarUrl
) {
    public static FriendResponse from(User u) {
        return new FriendResponse(u.getId(), u.getUsername(), u.getDisplayName(), u.getAvatarUrl());
    }
}