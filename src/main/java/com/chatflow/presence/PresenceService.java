package com.chatflow.presence;

import com.chatflow.room.ChatRoom;
import com.chatflow.room.ChatRoomRepository;
import com.chatflow.room.PrivateRoomJoinException;
import com.chatflow.room.RoomMemberRepository;
import com.chatflow.room.RoomNotFoundException;
import com.chatflow.user.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks who is online per room, backed by Redis.
 *
 * Key layout:
 *   presence:room:{roomId}                        SET  of usernames currently in the room
 *   presence:room:{roomId}:user:{user}:sessions   SET  of sessionIds for that user
 *
 * Multi-tab correctness: a user is only removed from the room SET when their
 * last session in that room disconnects (the per-user sessions SET empties).
 *
 * Disconnect lookup: sessionUsernames maps sessionId -> username so disconnect
 * can resolve the user even if the STOMP accessor's Principal is null (which
 * happens after a transport-level WebSocket close).
 */
@Service
public class PresenceService {

    private static final Logger log = LoggerFactory.getLogger(PresenceService.class);

    private static final Duration ROOM_TTL = Duration.ofMinutes(30);
    private static final String ROOM_KEY = "presence:room:%d";
    private static final String USER_SESSIONS_KEY = "presence:room:%d:user:%s:sessions";

    private final StringRedisTemplate redis;
    private final ChatRoomRepository chatRoomRepository;
    private final RoomMemberRepository roomMemberRepository;

    /** sessionId -> set of roomIds that session has subscribed to. */
    private final Map<String, Set<Long>> sessionRooms = new ConcurrentHashMap<>();

    /** sessionId -> username, so disconnect can look up the user even if Principal is null. */
    private final Map<String, String> sessionUsernames = new ConcurrentHashMap<>();

    public PresenceService(
        StringRedisTemplate redis,
        ChatRoomRepository chatRoomRepository,
        RoomMemberRepository roomMemberRepository
    ) {
        this.redis = redis;
        this.chatRoomRepository = chatRoomRepository;
        this.roomMemberRepository = roomMemberRepository;
    }

    public void userSubscribed(String sessionId, String username, Long roomId) {
        String roomKey = String.format(ROOM_KEY, roomId);
        String sessionsKey = String.format(USER_SESSIONS_KEY, roomId, username);

        redis.opsForSet().add(roomKey, username);
        redis.opsForSet().add(sessionsKey, sessionId);
        redis.expire(roomKey, ROOM_TTL);
        redis.expire(sessionsKey, ROOM_TTL);

        sessionUsernames.put(sessionId, username);
        sessionRooms.computeIfAbsent(sessionId, k -> ConcurrentHashMap.newKeySet()).add(roomId);
        log.debug("Presence: user {} subscribed to room {} (session {})", username, roomId, sessionId);
    }

    public void sessionDisconnected(String sessionId) {
        String username = sessionUsernames.remove(sessionId);
        Set<Long> rooms = sessionRooms.remove(sessionId);
        if (username == null || rooms == null || rooms.isEmpty()) {
            return;
        }

        for (Long roomId : rooms) {
            String roomKey = String.format(ROOM_KEY, roomId);
            String sessionsKey = String.format(USER_SESSIONS_KEY, roomId, username);

            redis.opsForSet().remove(sessionsKey, sessionId);
            Long remaining = redis.opsForSet().size(sessionsKey);

            if (remaining == null || remaining == 0) {
                redis.opsForSet().remove(roomKey, username);
                redis.delete(sessionsKey);
            }
            log.debug("Presence: user {} disconnected from room {} (session {})", username, roomId, sessionId);
        }
    }

    /**
     * Query online users for a room, enforcing private-room membership.
     */
    public Set<String> getOnlineUsers(Long roomId, User requester) {
        ChatRoom room = chatRoomRepository.findById(roomId)
            .orElseThrow(() -> new RoomNotFoundException(roomId));

        if (room.isPrivate() && !roomMemberRepository.existsByRoomAndUser(room, requester)) {
            throw new PrivateRoomJoinException(roomId);
        }

        Set<String> members = redis.opsForSet().members(String.format(ROOM_KEY, roomId));
        return members == null ? Set.of() : members;
    }
}