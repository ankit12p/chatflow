package com.chatflow.dm;

import com.chatflow.user.User;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.time.Instant;

@Entity
@Table(
    name = "direct_messages",
    indexes = {
        @Index(name = "idx_dm_sender_sent", columnList = "sender_id, sent_at DESC"),
        @Index(name = "idx_dm_recipient_sent", columnList = "recipient_id, sent_at DESC")
    }
)
@Getter
@Setter
@NoArgsConstructor
@ToString(exclude = {"sender", "recipient"})
public class DirectMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sender_id", nullable = false)
    private User sender;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipient_id", nullable = false)
    private User recipient;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "sent_at", nullable = false, updatable = false)
    private Instant sentAt;

    @PrePersist
    void onCreate() {
        if (this.sentAt == null) {
            this.sentAt = Instant.now();
        }
    }
}