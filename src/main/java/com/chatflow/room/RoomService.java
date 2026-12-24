package com.chatflow.room;

import com.chatflow.room.dto.CreateRoomRequest;
import com.chatflow.room.dto.RoomMemberResponse;
import com.chatflow.room.dto.RoomResponse;
import com.chatflow.user.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class RoomService {

    private final ChatRoomRepository chatRoomRepository;
    private final RoomMemberRepository roomMemberRepository;

    public RoomService(ChatRoomRepository chatRoomRepository, RoomMemberRepository roomMemberRepository) {
        this.chatRoomRepository = chatRoomRepository;
        this.roomMemberRepository = roomMemberRepository;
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
        return chatRoomRepository.findPublicRooms().stream()
            .map(room -> RoomResponse.from(room, roomMemberRepository.countByRoom(room)))
            .toList();
    }

    @Transactional(readOnly = true)
    public List<RoomResponse> listMyRooms(User user) {
        return roomMemberRepository.findByUser(user).stream()
            .map(RoomMember::getRoom)
            .map(room -> RoomResponse.from(room, roomMemberRepository.countByRoom(room)))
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
}