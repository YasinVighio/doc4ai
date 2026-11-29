package org.codekraken.doc4ai.changerequest.domain;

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

/** A request to change a published document. It never changes the published content by itself. */
@Entity
@Table(name = "change_request")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChangeRequest extends org.codekraken.doc4ai.common.IdentifiedEntity {

    @Override
    protected Object identifier() {
        return id;
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "document_id", nullable = false)
    private long documentId;

    private String message;

    @Setter
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ChangeRequestStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "recipient_type", nullable = false)
    private RecipientType recipientType;

    @Setter
    @Column(name = "assignee_user_id")
    private Long assigneeUserId;

    @Column(name = "submitted_by", nullable = false)
    private String submittedBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public ChangeRequest(long documentId, String message, RecipientType recipientType, Long assigneeUserId,
            String submittedBy, Instant createdAt) {
        this.documentId = documentId;
        this.message = message;
        this.status = ChangeRequestStatus.CHANGE_REQUESTED;
        this.recipientType = recipientType;
        this.assigneeUserId = assigneeUserId;
        this.submittedBy = submittedBy;
        this.createdAt = createdAt;
    }
}
