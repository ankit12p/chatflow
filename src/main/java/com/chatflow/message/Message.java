package com.chatflow.message;

import com.chatflow.room.ChatRoom;
import com.chatflow.user.User;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.time.Instant;

@Entity
@Table(
    name = "messages",
    indexes = @Index(name = "idx_messages_room_sent_at", columnList = "room_id, sent_at DESC")
)
@Getter
@Setter
@NoArgsConstructor
@ToString(exclude = {"room", "sender"})
public class Message {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    private ChatRoom room;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sender_id", nullable = false)
    private User sender;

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