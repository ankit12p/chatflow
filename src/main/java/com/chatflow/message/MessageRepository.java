package com.chatflow.message;

import com.chatflow.room.ChatRoom;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface MessageRepository extends JpaRepository<Message, Long> {

    @EntityGraph(attributePaths = {"sender"})
    Page<Message> findByRoomOrderBySentAtDescIdDesc(ChatRoom room, Pageable pageable);

    long countByRoom(ChatRoom room);
}