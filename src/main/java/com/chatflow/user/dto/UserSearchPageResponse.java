package com.chatflow.user.dto;

import java.util.List;

public record UserSearchPageResponse(
    List<UserSearchResult> content,
    int page,
    int size,
    long totalElements,
    int totalPages
) {}