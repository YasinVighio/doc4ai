package org.codekraken.doc4ai.docgroup.dto;

import org.codekraken.doc4ai.workspace.domain.PublishingMode;

public record DocGroupDto(long id, long workspaceId, String name, String description,
        PublishingMode publishingMode, PublishingMode effectivePublishingMode) {
}
