package com.chatflow.room;

import com.chatflow.room.dto.CreateRoomRequest;
import com.chatflow.room.dto.RoomMemberResponse;
import com.chatflow.room.dto.RoomResponse;
import com.chatflow.message.MessageRepository;
import com.chatflow.user.User;
import com.chatflow.user.UserNotFoundException;
import com.chatflow.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Service
public class RoomService {

    private final ChatRoomRepository chatRoomRepository;
    private final RoomMemberRepository roomMemberRepository;
    private final MessageRepository messageRepository;
    private final UserRepository userRepository;

    public RoomService(ChatRoomRepository chatRoomRepository, RoomMemberRepository roomMemberRepository,
        MessageRepository messageRepository,
        UserRepository userRepository
    ) {
        this.chatRoomRepository = chatRoomRepository;
        this.roomMemberRepository = roomMemberRepository;
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public RoomResponse createRoom(CreateRoomRequest request, User creator) {
        String trimmedName = request.name().trim();
        if (chatRoomRepository.existsByName(trimmedName)) {
            throw new RoomNameTakenException(trimmedName);
        }

        ChatRoom room = new ChatRoom();
        room.setName(trimmedName);
        room.setDescription(request.description() == null ? null : request.description().trim());
        room.setPrivate(Boolean.TRUE.equals(request.isPrivate()));
        room.setCreatedBy(creator);
        ChatRoom saved = chatRoomRepository.save(room);

        RoomMember ownerMember = new RoomMember();
        ownerMember.setRoom(saved);
        ownerMember.setUser(creator);
        ownerMember.setRole(RoomRole.OWNER);
        roomMemberRepository.save(ownerMember);

        return RoomResponse.from(saved, 1L);
    }

    @Transactional(readOnly = true)
    public List<RoomResponse> listPublicRooms() {
        List<ChatRoom> rooms = chatRoomRepository.findPublicRooms();
        if (rooms.isEmpty()) return List.of();

        List<Long> ids = rooms.stream().map(ChatRoom::getId).toList();
        Map<Long, Long> countsById = new HashMap<>();
        for (Object[] row : roomMemberRepository.countByRoomIds(ids)) {
            countsById.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }
        return rooms.stream()
            .map(room -> RoomResponse.from(room, countsById.getOrDefault(room.getId(), 0L)))
            .toList();
    }

    @Transactional(readOnly = true)
    public List<RoomResponse> listMyRooms(User user) {
        List<RoomMember> memberships = roomMemberRepository.findByUser(user);
        if (memberships.isEmpty()) return List.of();

        List<ChatRoom> rooms = memberships.stream().map(RoomMember::getRoom).toList();
        List<Long> ids = rooms.stream().map(ChatRoom::getId).toList();
        Map<Long, Long> countsById = new HashMap<>();
        for (Object[] row : roomMemberRepository.countByRoomIds(ids)) {
            countsById.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }
        return rooms.stream()
            .map(room -> RoomResponse.from(room, countsById.getOrDefault(room.getId(), 0L)))
            .toList();
    }

    @Transactional(readOnly = true)
    public RoomResponse getRoom(Long id) {
        ChatRoom room = chatRoomRepository.findById(id)
            .orElseThrow(() -> new RoomNotFoundException(id));
        return RoomResponse.from(room, roomMemberRepository.countByRoom(room));
    }

    @Transactional
    public RoomResponse joinRoom(Long roomId, User user) {
        ChatRoom room = chatRoomRepository.findById(roomId)
            .orElseThrow(() -> new RoomNotFoundException(roomId));

        if (roomMemberRepository.existsByRoomAndUser(room, user)) {
            throw new AlreadyMemberException(roomId, user.getUsername());
        }

        if (room.isPrivate()) {
            throw new PrivateRoomJoinException(roomId);
        }

        RoomMember member = new RoomMember();
        member.setRoom(room);
        member.setUser(user);
        member.setRole(RoomRole.MEMBER);
        roomMemberRepository.save(member);

        long count = roomMemberRepository.countByRoom(room);
        return RoomResponse.from(room, count);
    }

    @Transactional(readOnly = true)
    public List<RoomMemberResponse> listMembers(Long roomId) {
        ChatRoom room = chatRoomRepository.findById(roomId)
            .orElseThrow(() -> new RoomNotFoundException(roomId));
        return roomMemberRepository.findByRoom(room).stream()
            .map(RoomMemberResponse::from)
            .toList();
    }

    @Transactional
    public void deleteRoom(Long roomId, User requester) {
        ChatRoom room = chatRoomRepository.findById(roomId)
            .orElseThrow(() -> new RoomNotFoundException(roomId));

        if (!room.getCreatedBy().getId().equals(requester.getId())) {
            throw new NotRoomOwnerException(roomId);
        }

        // Cascade delete in FK-safe order: messages -> members -> room
        messageRepository.deleteByRoom(room);
        roomMemberRepository.deleteByRoom(room);
        chatRoomRepository.delete(room);
    }

    @Transactional
    public RoomMemberResponse addMember(Long roomId, Long userId, User requester) {
        ChatRoom room = chatRoomRepository.findById(roomId)
            .orElseThrow(() -> new RoomNotFoundException(roomId));

        if (!room.getCreatedBy().getId().equals(requester.getId())) {
            throw new NotRoomOwnerException(roomId);
        }

        User target = userRepository.findById(userId)
            .orElseThrow(() -> new UserNotFoundException(userId));

        // Idempotent: if already a member, return existing membership
        Optional<RoomMember> existing = roomMemberRepository.findByRoomAndUser(room, target);
        if (existing.isPresent()) {
            return RoomMemberResponse.from(existing.get());
        }

        RoomMember member = new RoomMember();
        member.setRoom(room);
        member.setUser(target);
        member.setRole(RoomRole.MEMBER);
        RoomMember saved = roomMemberRepository.save(member);
        return RoomMemberResponse.from(saved);
    }

    @Transactional
    public void removeMember(Long roomId, Long userId, User requester) {
        ChatRoom room = chatRoomRepository.findById(roomId)
            .orElseThrow(() -> new RoomNotFoundException(roomId));

        if (!room.getCreatedBy().getId().equals(requester.getId())) {
            throw new NotRoomOwnerException(roomId);
        }

        if (room.getCreatedBy().getId().equals(userId)) {
            throw new IllegalArgumentException("Cannot remove the room owner; delete the room instead");
        }

        User target = userRepository.findById(userId)
            .orElseThrow(() -> new UserNotFoundException(userId));

        roomMemberRepository.deleteByRoomAndUser(room, target);
    }

    @Transactional
    public void leaveRoom(Long roomId, User requester) {
        ChatRoom room = chatRoomRepository.findById(roomId)
            .orElseThrow(() -> new RoomNotFoundException(roomId));

        if (room.getCreatedBy().getId().equals(requester.getId())) {
            throw new IllegalArgumentException("Room owner cannot leave; delete the room instead");
        }

        roomMemberRepository.deleteByRoomAndUser(room, requester);
    }
}