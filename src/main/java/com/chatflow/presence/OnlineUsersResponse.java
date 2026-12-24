package com.chatflow.presence;

import java.util.Set;

public record OnlineUsersResponse(Long roomId, int count, Set<String> users) {}