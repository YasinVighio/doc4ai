package org.codekraken.doc4ai.document.dto;

import java.time.Instant;
import java.util.Set;

import org.codekraken.doc4ai.document.domain.DocumentStatus;
import org.codekraken.doc4ai.document.domain.RejectionDisposition;

/** {@code stagedContent} is only set while an update waits for approval. */
public record DocumentDto(long id, String title, long documentTypeId, String documentTypeName, String content,
        Set<String> tags, DocumentStatus status, int currentVersion, DestinationRef destination,
        String authorUsername, String stagedContent, RejectionDisposition rejectionDisposition,
        Instant rejectedAt) {
}
