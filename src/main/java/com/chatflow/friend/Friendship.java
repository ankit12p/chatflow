package com.chatflow.friend;

import com.chatflow.user.User;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.time.Instant;

/**
 * A symmetric friendship. The pair is CANONICALISED so user_a_id < user_b_id —
 * exactly one row per pair, regardless of who added whom. Prevents duplicate
 * rows from concurrent add requests (unique constraint is the DB-level backstop).
 */
@Entity
@Table(
    name = "friendships",
    uniqueConstraints = @UniqueConstraint(name = "uk_friendship_pair", columnNames = {"user_a_id", "user_b_id"})
)
@Getter
@Setter
@NoArgsConstructor
@ToString(exclude = {"userA", "userB"})
public class Friendship {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_a_id", nullable = false)
    private User userA;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_b_id", nullable = false)
    private User userB;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }
}