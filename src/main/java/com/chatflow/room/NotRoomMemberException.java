package com.chatflow.room;

public class NotRoomMemberException extends RuntimeException {
    public NotRoomMemberException(Long roomId, String username) {
        super("User " + username + " is not a member of room " + roomId);
    }
}