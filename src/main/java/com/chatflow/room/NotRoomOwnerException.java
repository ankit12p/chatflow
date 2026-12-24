package com.chatflow.room;

public class NotRoomOwnerException extends RuntimeException {
    public NotRoomOwnerException(Long roomId) {
        super("You must be the owner of room " + roomId + " to perform this action");
    }
}