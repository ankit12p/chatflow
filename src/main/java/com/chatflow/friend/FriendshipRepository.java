package com.chatflow.friend;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Set;

@Repository
public interface FriendshipRepository extends JpaRepository<Friendship, Long> {

    boolean existsByUserAIdAndUserBId(Long userAId, Long userBId);

    void deleteByUserAIdAndUserBId(Long userAId, Long userBId);

    @EntityGraph(attributePaths = {"userA", "userB"})
    @Query("SELECT f FROM Friendship f WHERE f.userA.id = :uid OR f.userB.id = :uid")
    List<Friendship> findAllForUser(@Param("uid") Long userId);

    @Query("""
        SELECT CASE WHEN f.userA.id = :uid THEN f.userB.id ELSE f.userA.id END
        FROM Friendship f
        WHERE f.userA.id = :uid OR f.userB.id = :uid
    """)
    Set<Long> findFriendIdsForUser(@Param("uid") Long userId);

    @Query("SELECT f FROM Friendship f WHERE f.userA.id IN :userIds OR f.userB.id IN :userIds")
    List<Friendship> findEdgesIncidentTo(@Param("userIds") Set<Long> userIds);
}