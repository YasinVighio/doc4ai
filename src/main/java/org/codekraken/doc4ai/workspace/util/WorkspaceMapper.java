package org.codekraken.doc4ai.workspace.util;

import org.codekraken.doc4ai.workspace.domain.Workspace;
import org.codekraken.doc4ai.workspace.dto.WorkspaceDto;

public final class WorkspaceMapper {

    private WorkspaceMapper() {
    }

    public static WorkspaceDto toDto(Workspace workspace) {
        return new WorkspaceDto(workspace.getId(), workspace.getName(), workspace.getDescription(),
                workspace.getPublishingMode());
    }
}
