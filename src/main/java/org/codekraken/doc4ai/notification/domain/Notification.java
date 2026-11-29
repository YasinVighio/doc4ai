package org.codekraken.doc4ai.notification.domain;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "notification")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Notification extends org.codekraken.doc4ai.common.IdentifiedEntity {

    @Override
    protected Object identifier() {
        return id;
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private NotificationType type;

    /** Null when the document no longer exists. */
    @Column(name = "document_id", updatable = false)
    private Long documentId;

    @Column(nullable = false, updatable = false)
    private String message;

    @Setter
    @Column(name = "is_read", nullable = false)
    private boolean read;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public Notification(long userId, NotificationType type, Long documentId, String message, Instant createdAt) {
        this.userId = userId;
        this.type = type;
        this.documentId = documentId;
        this.message = message;
        this.createdAt = createdAt;
    }
}
