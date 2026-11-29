package org.codekraken.doc4ai.docgroup.domain;

import org.codekraken.doc4ai.workspace.domain.PublishingMode;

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
@Table(name = "doc_group")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DocGroup extends org.codekraken.doc4ai.common.IdentifiedEntity {

    @Override
    protected Object identifier() {
        return id;
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "workspace_id", nullable = false, updatable = false)
    private long workspaceId;

    @Setter
    @Column(nullable = false)
    private String name;

    @Setter
    private String description;

    /** Own publishing mode; null means the workspace's mode applies. */
    @Setter
    @Enumerated(EnumType.STRING)
    @Column(name = "publishing_mode")
    private PublishingMode publishingMode;

    public DocGroup(long workspaceId, String name, String description, PublishingMode publishingMode) {
        this.workspaceId = workspaceId;
        this.name = name;
        this.description = description;
        this.publishingMode = publishingMode;
    }
}
