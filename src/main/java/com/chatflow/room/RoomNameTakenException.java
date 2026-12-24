package com.chatflow.room;

public class RoomNameTakenException extends RuntimeException {
    public RoomNameTakenException(String name) {
        super("Room name already taken: " + name);
    }
}