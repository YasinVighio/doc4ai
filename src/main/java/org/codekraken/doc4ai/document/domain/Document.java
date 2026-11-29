package org.codekraken.doc4ai.document.domain;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "document")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Document extends org.codekraken.doc4ai.common.IdentifiedEntity {

    @Override
    protected Object identifier() {
        return id;
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(name = "document_type_id", nullable = false)
    private long documentTypeId;

    @JdbcTypeCode(SqlTypes.LONGVARCHAR)
    private String content;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "document_tag", joinColumns = @JoinColumn(name = "document_id"))
    @Column(name = "tag", nullable = false)
    private Set<String> tags = new HashSet<>();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DocumentStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "destination_type", nullable = false)
    private DestinationType destinationType;

    @Column(name = "destination_id")
    private Long destinationId;

    /** Null once the author's account is deleted; the username snapshot below stays. */
    @Column(name = "author_id")
    private Long authorId;

    @Column(name = "author_username", nullable = false)
    private String authorUsername;

    @Column(name = "current_version", nullable = false)
    private int currentVersion;

    @Column(name = "staged_title")
    private String stagedTitle;

    @Column(name = "staged_document_type_id")
    private Long stagedDocumentTypeId;

    @JdbcTypeCode(SqlTypes.LONGVARCHAR)
    @Column(name = "staged_content")
    private String stagedContent;

    @Column(name = "staged_tags")
    private String stagedTags;

    @Column(name = "staged_by")
    private String stagedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "rejection_disposition")
    private RejectionDisposition rejectionDisposition;

    @Column(name = "rejected_at")
    private Instant rejectedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Document(String title, long documentTypeId, String content, Set<String> tags, long authorId,
            String authorUsername, Instant now) {
        this.title = title;
        this.documentTypeId = documentTypeId;
        this.content = content;
        this.tags.addAll(tags);
        this.authorId = authorId;
        this.authorUsername = authorUsername;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public boolean hasStagedUpdate() {
        return stagedContent != null;
    }

    public void clearStagedUpdate() {
        stagedTitle = null;
        stagedDocumentTypeId = null;
        stagedContent = null;
        stagedTags = null;
        stagedBy = null;
    }

    public void moveTo(DestinationType type, Long id) {
        this.destinationType = type;
        this.destinationId = id;
    }
}
