package com.chatflow.room;

public class PrivateRoomJoinException extends RuntimeException {
    public PrivateRoomJoinException(Long roomId) {
        super("Cannot join private room " + roomId + " without an invite");
    }
}