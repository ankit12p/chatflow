package com.chatflow.room;

public class AlreadyMemberException extends RuntimeException {
    public AlreadyMemberException(Long roomId, String username) {
        super("User " + username + " is already a member of room " + roomId);
    }
}