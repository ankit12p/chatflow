package com.chatflow.dm;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DirectMessageRepository extends JpaRepository<DirectMessage, Long> {

    @EntityGraph(attributePaths = {"sender", "recipient"})
    @Query("""
        SELECT dm FROM DirectMessage dm
        WHERE (dm.sender.id = :userA AND dm.recipient.id = :userB)
           OR (dm.sender.id = :userB AND dm.recipient.id = :userA)
        ORDER BY dm.sentAt DESC, dm.id DESC
    """)
    Page<DirectMessage> findBetween(
        @Param("userA") Long userA,
        @Param("userB") Long userB,
        Pageable pageable
    );

    /**
     * Returns the latest DirectMessage per conversation partner (other user).
     * Uses MAX(id) as the "latest" selector — IDs are monotonically increasing
     * and break ties deterministically when sentAt collides at same millisecond.
     */
    @EntityGraph(attributePaths = {"sender", "recipient"})
    @Query("""
        SELECT dm FROM DirectMessage dm
        WHERE dm.id IN (
            SELECT MAX(dm2.id) FROM DirectMessage dm2
            WHERE dm2.sender.id = :me OR dm2.recipient.id = :me
            GROUP BY CASE WHEN dm2.sender.id = :me THEN dm2.recipient.id ELSE dm2.sender.id END
        )
        ORDER BY dm.sentAt DESC, dm.id DESC
    """)
    List<DirectMessage> findLatestPerConversation(@Param("me") Long me);
}