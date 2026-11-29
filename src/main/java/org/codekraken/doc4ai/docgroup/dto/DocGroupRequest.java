package org.codekraken.doc4ai.docgroup.dto;

import org.codekraken.doc4ai.workspace.domain.PublishingMode;

/** {@code publishingMode} null means the doc group inherits the workspace mode. */
public record DocGroupRequest(String name, String description, PublishingMode publishingMode) {
}
