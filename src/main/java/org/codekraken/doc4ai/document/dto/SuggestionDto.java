package org.codekraken.doc4ai.document.dto;

import org.codekraken.doc4ai.document.domain.SuggestionStatus;

public record SuggestionDto(long id, long documentId, String proposedContent, String comment,
        SuggestionStatus status, String author) {
}
