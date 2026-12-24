package com.chatflow.room;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ChatRoomRepository extends JpaRepository<ChatRoom, Long> {

    Optional<ChatRoom> findByName(String name);

    boolean existsByName(String name);

    List<ChatRoom> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = {"createdBy"})
    @Query("select r from ChatRoom r where r.isPrivate = false order by r.createdAt desc")
    List<ChatRoom> findPublicRooms();
}