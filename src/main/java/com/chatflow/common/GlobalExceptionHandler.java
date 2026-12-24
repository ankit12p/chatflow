package com.chatflow.common;

import com.chatflow.auth.InvalidCredentialsException;
import com.chatflow.dm.DmRecipientNotFoundException;
import com.chatflow.friend.NotFriendsException;
import com.chatflow.user.UserNotFoundException;
import com.chatflow.auth.UserAlreadyExistsException;
import com.chatflow.room.AlreadyMemberException;
import com.chatflow.room.NotRoomMemberException;
import com.chatflow.room.PrivateRoomJoinException;
import com.chatflow.room.RoomNameTakenException;
import com.chatflow.room.RoomNotFoundException;
import com.chatflow.room.NotRoomOwnerException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> fieldErrors = new HashMap<>();
        ex.getBindingResult().getFieldErrors()
            .forEach(err -> fieldErrors.put(err.getField(), err.getDefaultMessage()));

        Map<String, Object> body = new HashMap<>();
        body.put("timestamp", Instant.now().toString());
        body.put("status", 400);
        body.put("error", "Validation failed");
        body.put("fields", fieldErrors);
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(UserAlreadyExistsException.class)
    public ResponseEntity<Map<String, Object>> handleUserConflict(UserAlreadyExistsException ex) {
        return error(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidCredentials(InvalidCredentialsException ex) {
        return error(HttpStatus.UNAUTHORIZED, ex.getMessage());
    }

    @ExceptionHandler(RoomNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleRoomNotFound(RoomNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(RoomNameTakenException.class)
    public ResponseEntity<Map<String, Object>> handleRoomNameTaken(RoomNameTakenException ex) {
        return error(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(AlreadyMemberException.class)
    public ResponseEntity<Map<String, Object>> handleAlreadyMember(AlreadyMemberException ex) {
        return error(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(PrivateRoomJoinException.class)
    public ResponseEntity<Map<String, Object>> handlePrivateRoomJoin(PrivateRoomJoinException ex) {
        return error(HttpStatus.FORBIDDEN, ex.getMessage());
    }

        @ExceptionHandler(NotRoomMemberException.class)
    public ResponseEntity<Map<String, Object>> handleNotRoomMember(NotRoomMemberException ex) {
        return error(HttpStatus.FORBIDDEN, ex.getMessage());
    }

        @ExceptionHandler(DmRecipientNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleDmRecipientNotFound(DmRecipientNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage());
    }

        @ExceptionHandler(NotFriendsException.class)
    public ResponseEntity<Map<String, Object>> handleNotFriends(NotFriendsException ex) {
        return error(HttpStatus.FORBIDDEN, ex.getMessage());
    }

    @ExceptionHandler(UserNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleUserNotFound(UserNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage());
    }

        @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleIllegalArgument(IllegalArgumentException ex) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

        @ExceptionHandler(NotRoomOwnerException.class)
    public ResponseEntity<Map<String, Object>> handleNotRoomOwner(NotRoomOwnerException ex) {
        return error(HttpStatus.FORBIDDEN, ex.getMessage());
    }

    private ResponseEntity<Map<String, Object>> error(HttpStatus status, String message) {
        Map<String, Object> body = new HashMap<>();
        body.put("timestamp", Instant.now().toString());
        body.put("status", status.value());
        body.put("error", message);
        return ResponseEntity.status(status).body(body);
    }
}