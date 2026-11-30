package org.codekraken.doc4ai.workspace.domain;

import java.util.HashSet;
import java.util.Set;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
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
@Table(name = "workspace")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Workspace extends org.codekraken.doc4ai.common.IdentifiedEntity {

    @Override
    protected Object identifier() {
        return id;
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Setter
    @Column(nullable = false)
    private String name;

    @Setter
    private String description;

    @Setter
    @Enumerated(EnumType.STRING)
    @Column(name = "publishing_mode", nullable = false)
    private PublishingMode publishingMode;

    @Column(name = "created_by", updatable = false)
    private Long createdBy;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "workspace_member", joinColumns = @JoinColumn(name = "workspace_id"))
    @Column(name = "user_id")
    private Set<Long> memberIds = new HashSet<>();

    public Workspace(String name, String description, PublishingMode publishingMode, long createdBy) {
        this.name = name;
        this.description = description;
        this.publishingMode = publishingMode;
        this.createdBy = createdBy;
        this.memberIds.add(createdBy);
    }
}
