package com.chatflow.room;

import com.chatflow.user.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RoomMemberRepository extends JpaRepository<RoomMember, Long> {

    Optional<RoomMember> findByRoomAndUser(ChatRoom room, User user);

    List<RoomMember> findByUser(User user);

    List<RoomMember> findByRoom(ChatRoom room);

    boolean existsByRoomAndUser(ChatRoom room, User user);

    long countByRoom(ChatRoom room);
}