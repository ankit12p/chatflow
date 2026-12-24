package com.chatflow.dm;

public class DmRecipientNotFoundException extends RuntimeException {
    public DmRecipientNotFoundException(String username) {
        super("User not found: " + username);
    }
}