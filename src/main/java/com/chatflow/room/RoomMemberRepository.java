package com.chatflow.room;

import com.chatflow.user.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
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

    @Modifying(clearAutomatically = true)
    @Query("DELETE FROM RoomMember rm WHERE rm.room = :room")
    int deleteByRoom(@Param("room") ChatRoom room);

    @Modifying(clearAutomatically = true)
    @Query("DELETE FROM RoomMember rm WHERE rm.room = :room AND rm.user = :user")
    int deleteByRoomAndUser(@Param("room") ChatRoom room, @Param("user") User user);
}