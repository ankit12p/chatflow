package com.chatflow.room.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateRoomRequest(
    @NotBlank(message = "name is required")
    @Size(min = 3, max = 100, message = "name must be 3-100 characters")
    String name,

    @Size(max = 500, message = "description must be at most 500 characters")
    String description,

    Boolean isPrivate
) {}