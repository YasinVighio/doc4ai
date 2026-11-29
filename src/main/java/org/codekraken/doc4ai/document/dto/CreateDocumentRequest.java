package org.codekraken.doc4ai.document.dto;

import java.util.Set;

public record CreateDocumentRequest(String title, long documentTypeId, String content, Set<String> tags,
        DestinationRef destination) {
}
