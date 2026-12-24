package com.chatflow.user.dto;

import com.chatflow.user.User;

/**
 * Public projection of a user for search results.
 * NEVER includes email or password.
 */
public record UserSearchResult(
    Long id,
    String username,
    String displayName,
    String avatarUrl,
    boolean isFriend
) {
    public static UserSearchResult from(User u, boolean isFriend) {
        return new UserSearchResult(
            u.getId(),
            u.getUsername(),
            u.getDisplayName(),
            u.getAvatarUrl(),
            isFriend
        );
    }
}