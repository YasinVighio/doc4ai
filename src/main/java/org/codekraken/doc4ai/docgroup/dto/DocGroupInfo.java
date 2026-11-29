package org.codekraken.doc4ai.docgroup.dto;

import org.codekraken.doc4ai.workspace.domain.PublishingMode;

/** Facts other features need about a doc group without a permission check. */
public record DocGroupInfo(long id, long workspaceId, PublishingMode effectivePublishingMode) {
}
