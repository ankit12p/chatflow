package com.chatflow.presence;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import org.springframework.web.socket.messaging.SessionSubscribeEvent;

import java.security.Principal;

/**
 * Bridges STOMP session lifecycle events to PresenceService.
 *
 * Listens for:
 *   SessionSubscribeEvent  -> user subscribed to a room topic -> mark online
 *   SessionDisconnectEvent -> session closed -> remove from all rooms
 *
 * Disconnect does NOT rely on the accessor Principal (which can be null after
 * a transport-level close) - PresenceService resolves the user from the
 * sessionId it recorded at subscribe time.
 */
@Component
public class WebSocketPresenceListener {

    private static final Logger log = LoggerFactory.getLogger(WebSocketPresenceListener.class);
    private static final String ROOM_TOPIC_PREFIX = "/topic/room.";

    private final PresenceService presenceService;

    public WebSocketPresenceListener(PresenceService presenceService) {
        this.presenceService = presenceService;
    }

    @EventListener
    public void onSessionSubscribe(SessionSubscribeEvent event) {
        StompHeaderAccessor accessor = getAccessor(event.getMessage());
        if (accessor == null) return;

        String destination = accessor.getDestination();
        if (destination == null || !destination.startsWith(ROOM_TOPIC_PREFIX)) return;

        Principal user = accessor.getUser();
        if (user == null) return;

        try {
            Long roomId = Long.parseLong(destination.substring(ROOM_TOPIC_PREFIX.length()));
            presenceService.userSubscribed(accessor.getSessionId(), user.getName(), roomId);
        } catch (NumberFormatException ex) {
            log.warn("Ignoring subscription to non-numeric room topic: {}", destination);
        }
    }

    @EventListener
    public void onSessionDisconnect(SessionDisconnectEvent event) {
        StompHeaderAccessor accessor = getAccessor(event.getMessage());
        if (accessor == null) return;

        // Do not require accessor.getUser() - it can be null after transport close.
        // PresenceService resolves the user from the recorded sessionId.
        presenceService.sessionDisconnected(accessor.getSessionId());
    }

    private StompHeaderAccessor getAccessor(org.springframework.messaging.Message<?> message) {
        StompHeaderAccessor accessor =
            MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        return accessor != null ? accessor : StompHeaderAccessor.wrap(message);
    }
}