package com.chatflow.message;

import com.chatflow.message.dto.MessagePageResponse;
import com.chatflow.message.dto.MessageResponse;
import com.chatflow.room.ChatRoom;
import com.chatflow.room.ChatRoomRepository;
import com.chatflow.room.NotRoomMemberException;
import com.chatflow.room.PrivateRoomJoinException;
import com.chatflow.room.RoomMemberRepository;
import com.chatflow.room.RoomNotFoundException;
import com.chatflow.user.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class MessageService {

    private static final int MAX_PAGE_SIZE = 100;

    private final MessageRepository messageRepository;
    private final ChatRoomRepository chatRoomRepository;
    private final RoomMemberRepository roomMemberRepository;
    private final SimpMessagingTemplate messagingTemplate;

    public MessageService(
        MessageRepository messageRepository,
        ChatRoomRepository chatRoomRepository,
        RoomMemberRepository roomMemberRepository,
        SimpMessagingTemplate messagingTemplate
    ) {
        this.messageRepository = messageRepository;
        this.chatRoomRepository = chatRoomRepository;
        this.roomMemberRepository = roomMemberRepository;
        this.messagingTemplate = messagingTemplate;
    }

    @Transactional(readOnly = true)
    public MessagePageResponse getRoomHistory(Long roomId, User requester, int page, int size) {
        ChatRoom room = chatRoomRepository.findById(roomId)
            .orElseThrow(() -> new RoomNotFoundException(roomId));

        // Private rooms: only members can read history.
        // Public rooms: any authenticated user can read history (preview).
        if (room.isPrivate() && !roomMemberRepository.existsByRoomAndUser(room, requester)) {
            throw new PrivateRoomJoinException(roomId);
        }

        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), MAX_PAGE_SIZE);

        Page<Message> result = messageRepository.findByRoomOrderBySentAtDescIdDesc(
            room, PageRequest.of(safePage, safeSize));

        List<MessageResponse> content = result.getContent().stream()
            .map(MessageResponse::from)
            .toList();

        return new MessagePageResponse(
            content,
            result.getNumber(),
            result.getSize(),
            result.getTotalElements(),
            result.getTotalPages()
        );
    }

    @Transactional
    public MessageResponse sendMessage(Long roomId, User sender, String content) {
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("Message content cannot be blank");
        }

        ChatRoom room = chatRoomRepository.findById(roomId)
            .orElseThrow(() -> new RoomNotFoundException(roomId));

        // Participation requires membership, unlike reading (which is open for public rooms).
        if (!roomMemberRepository.existsByRoomAndUser(room, sender)) {
            throw new NotRoomMemberException(roomId, sender.getUsername());
        }

        Message message = new Message();
        message.setRoom(room);
        message.setSender(sender);
        message.setContent(content.trim());

        Message saved = messageRepository.save(message);
        MessageResponse response = MessageResponse.from(saved);

        // Broadcast after save. NOTE: this fires inside @Transactional, so a subscriber
        // that immediately queries history might race the commit. Acceptable for MVP;
        // a stricter design would use @TransactionalEventListener(phase = AFTER_COMMIT).
        messagingTemplate.convertAndSend("/topic/room." + roomId, response);

        return response;
    }
}