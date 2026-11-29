package org.codekraken.doc4ai.document.util;

import java.util.Set;

import org.codekraken.doc4ai.document.domain.Document;
import org.codekraken.doc4ai.document.domain.DocumentReview;
import org.codekraken.doc4ai.document.domain.DocumentVersion;
import org.codekraken.doc4ai.document.domain.Suggestion;
import org.codekraken.doc4ai.document.dto.DestinationRef;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.document.dto.ReviewDto;
import org.codekraken.doc4ai.document.dto.SuggestionDto;
import org.codekraken.doc4ai.document.dto.VersionDto;

public final class DocumentMapper {

    private DocumentMapper() {
    }

    public static DocumentDto toDto(Document document, String documentTypeName) {
        return new DocumentDto(document.getId(), document.getTitle(), document.getDocumentTypeId(),
                documentTypeName, document.getContent(), Set.copyOf(document.getTags()), document.getStatus(),
                document.getCurrentVersion(),
                new DestinationRef(document.getDestinationType(), document.getDestinationId()),
                document.getAuthorUsername(), document.getStagedContent(), document.getRejectionDisposition(),
                document.getRejectedAt());
    }

    public static VersionDto toDto(DocumentVersion version) {
        return new VersionDto(version.getVersionNumber(), version.getTitle(), version.getContent(),
                TagUtil.split(version.getTags()), version.getCreatedBy(), version.getCreatedAt());
    }

    public static ReviewDto toDto(DocumentReview review) {
        return new ReviewDto(review.getReviewer(), review.getDecision(), review.getCreatedAt());
    }

    public static SuggestionDto toDto(Suggestion suggestion) {
        return new SuggestionDto(suggestion.getId(), suggestion.getDocumentId(), suggestion.getProposedContent(),
                suggestion.getComment(), suggestion.getStatus(), suggestion.getAuthor());
    }
}
