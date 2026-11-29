package org.codekraken.doc4ai.document.domain;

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

@Entity
@Table(name = "document_review")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DocumentReview extends org.codekraken.doc4ai.common.IdentifiedEntity {

    @Override
    protected Object identifier() {
        return id;
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "document_id", nullable = false)
    private long documentId;

    @Column(nullable = false)
    private String reviewer;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReviewDecision decision;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public DocumentReview(long documentId, String reviewer, ReviewDecision decision, Instant createdAt) {
        this.documentId = documentId;
        this.reviewer = reviewer;
        this.decision = decision;
        this.createdAt = createdAt;
    }
}
