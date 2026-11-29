package org.codekraken.doc4ai.document;

import java.util.List;

import org.codekraken.doc4ai.audit.AuditService;
import org.codekraken.doc4ai.document.DocumentSupport.Actor;
import org.codekraken.doc4ai.document.domain.Document;
import org.codekraken.doc4ai.document.domain.DocumentStatus;
import org.codekraken.doc4ai.document.domain.Suggestion;
import org.codekraken.doc4ai.document.domain.SuggestionStatus;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.document.dto.SuggestionDto;
import org.codekraken.doc4ai.document.exception.InvalidDocumentStateException;
import org.codekraken.doc4ai.document.exception.SuggestionNotFoundException;
import org.codekraken.doc4ai.document.util.DocumentMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

/** Suggestions are proposed content changes on documents that wait for review. */
@Service
@RequiredArgsConstructor
public class SuggestionService {

    private static final String TARGET_TYPE = "SUGGESTION";

    private final SuggestionRepository suggestions;
    private final DocumentSupport support;
    private final AuditService auditService;

    @Transactional
    public SuggestionDto addSuggestion(String actor, long documentId, String proposedContent, String comment) {
        Actor user = support.actor(actor);
        Document document = support.requireVisible(user, documentId);
        requirePending(document);
        support.requireAllowed(user, "ADD_SUGGESTION", support.scopeOf(document));
        Suggestion suggestion = suggestions.save(new Suggestion(documentId, proposedContent, comment,
                user.username(), support.now()));
        return DocumentMapper.toDto(suggestion);
    }

    @Transactional(readOnly = true)
    public List<SuggestionDto> listSuggestions(String actor, long documentId) {
        support.requireVisible(support.actor(actor), documentId);
        return suggestions.findByDocumentIdOrderByIdAsc(documentId).stream().map(DocumentMapper::toDto).toList();
    }

    /** Replaces the content of the pending document in place: no new version, no new document. */
    @Transactional
    public DocumentDto applySuggestion(String actor, long suggestionId) {
        Actor user = support.actor(actor);
        Suggestion suggestion = suggestions.findById(suggestionId)
                .orElseThrow(() -> new SuggestionNotFoundException(suggestionId));
        Document document = support.requireVisible(user, suggestion.getDocumentId());
        requirePending(document);
        if (!support.isOwnPendingOrRejected(user, document)) {
            support.requireAllowed(user, "UPDATE", support.scopeOf(document));
        }
        if (suggestion.getStatus() != SuggestionStatus.OPEN) {
            throw new InvalidDocumentStateException("Suggestion " + suggestionId + " is already applied");
        }
        document.setContent(suggestion.getProposedContent());
        document.setUpdatedAt(support.now());
        suggestion.setStatus(SuggestionStatus.APPLIED);
        auditService.record(actor, "SUGGESTION_APPLIED", TARGET_TYPE, String.valueOf(suggestionId), null);
        return support.toDto(document);
    }

    private static void requirePending(Document document) {
        if (document.getStatus() != DocumentStatus.PENDING_REVIEW) {
            throw new InvalidDocumentStateException("Suggestions are only possible on documents waiting for review");
        }
    }
}
