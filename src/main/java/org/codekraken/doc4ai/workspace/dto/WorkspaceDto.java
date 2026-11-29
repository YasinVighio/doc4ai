package org.codekraken.doc4ai.workspace.dto;

import org.codekraken.doc4ai.workspace.domain.PublishingMode;

public record WorkspaceDto(long id, String name, String description, PublishingMode publishingMode) {
}
