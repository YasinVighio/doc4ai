package org.codekraken.doc4ai.document.dto;

import java.time.Instant;
import java.util.Set;

public record VersionDto(int number, String title, String content, Set<String> tags, String createdBy,
        Instant createdAt) {
}
