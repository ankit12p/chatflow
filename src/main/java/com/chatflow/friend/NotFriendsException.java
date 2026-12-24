package com.chatflow.friend;

public class NotFriendsException extends RuntimeException {
    public NotFriendsException(String recipientUsername) {
        super("You must be friends with " + recipientUsername + " to send a direct message");
    }
}