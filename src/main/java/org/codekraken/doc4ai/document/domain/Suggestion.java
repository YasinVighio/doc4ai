package org.codekraken.doc4ai.document.domain;

import java.time.Instant;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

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
@Table(name = "suggestion")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Suggestion extends org.codekraken.doc4ai.common.IdentifiedEntity {

    @Override
    protected Object identifier() {
        return id;
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "document_id", nullable = false)
    private long documentId;

    @JdbcTypeCode(SqlTypes.LONGVARCHAR)
    @Column(name = "proposed_content")
    private String proposedContent;

    @Column(name = "note")
    private String comment;

    @Setter
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SuggestionStatus status;

    @Column(nullable = false)
    private String author;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public Suggestion(long documentId, String proposedContent, String comment, String author, Instant createdAt) {
        this.documentId = documentId;
        this.proposedContent = proposedContent;
        this.comment = comment;
        this.status = SuggestionStatus.OPEN;
        this.author = author;
        this.createdAt = createdAt;
    }
}
