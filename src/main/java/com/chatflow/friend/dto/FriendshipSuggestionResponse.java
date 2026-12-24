package com.chatflow.friend.dto;

public record FriendshipSuggestionResponse(
    Long userId,
    String username,
    String displayName,
    String avatarUrl,
    int mutualFriends,
    String reason
) {}