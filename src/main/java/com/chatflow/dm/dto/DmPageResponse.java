package com.chatflow.dm.dto;

import java.util.List;

public record DmPageResponse(
    List<DmMessageResponse> content,
    int page,
    int size,
    long totalElements,
    int totalPages
) {}