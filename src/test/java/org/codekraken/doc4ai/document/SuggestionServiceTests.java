package org.codekraken.doc4ai.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.codekraken.doc4ai.Phase2TestSupport;
import org.codekraken.doc4ai.document.domain.DocumentStatus;
import org.codekraken.doc4ai.document.domain.SuggestionStatus;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.document.dto.SuggestionDto;
import org.codekraken.doc4ai.doctype.dto.DocumentTypeDto;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.workspace.domain.PublishingMode;
import org.codekraken.doc4ai.workspace.dto.WorkspaceDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

class SuggestionServiceTests extends Phase2TestSupport {

    private DocumentDto pending;

    @BeforeEach
    void setUp() {
        DocumentTypeDto type = docType();
        WorkspaceDto ws = workspace(PublishingMode.APPROVAL);
        allow("author", Scope.workspace(ws.id()), "DOCUMENT", "CREATE", "UPDATE", "VIEW");
        allow("reviewer", Scope.workspace(ws.id()), "DOCUMENT", "VIEW", "ADD_SUGGESTION");
        allow("bystander", Scope.workspace(ws.id()), "DOCUMENT", "VIEW");
        pending = createDoc("author", type.id(), inWorkspace(ws.id()), "Guide");
    }

    @Test
    @DisplayName("P2-27: suggestion on a pending document is stored OPEN with its author and comment")
    void shouldStoreOpenSuggestion_whenUserMayAddSuggestion() {
        SuggestionDto suggestion = suggestionService.addSuggestion("reviewer", pending.id(), CHANGED, "Clearer");

        assertThat(suggestion.status()).isEqualTo(SuggestionStatus.OPEN);
        assertThat(suggestion.author()).isEqualTo("reviewer");
        assertThat(suggestion.comment()).isEqualTo("Clearer");
        assertThat(suggestion.proposedContent()).isEqualTo(CHANGED);
        assertThat(suggestionService.listSuggestions("author", pending.id())).extracting(SuggestionDto::id)
                .containsExactly(suggestion.id());
    }

    @Test
    @DisplayName("P2-27: adding a suggestion without DOCUMENT:ADD_SUGGESTION is denied")
    void shouldDenySuggestion_whenUserLacksPermission() {
        assertThatThrownBy(() -> suggestionService.addSuggestion("bystander", pending.id(), CHANGED, "x"))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(suggestionService.listSuggestions("author", pending.id())).isEmpty();
    }

    @Test
    @DisplayName("P2-27: applying a suggestion changes content in place, no version, no new document")
    void shouldChangeContentInPlace_whenSuggestionApplied() {
        SuggestionDto suggestion = suggestionService.addSuggestion("reviewer", pending.id(), CHANGED, "Clearer");

        DocumentDto result = suggestionService.applySuggestion("author", suggestion.id());

        assertThat(result.id()).isEqualTo(pending.id());
        assertThat(result.content()).isEqualTo(CHANGED);
        assertThat(result.status()).isEqualTo(DocumentStatus.PENDING_REVIEW);
        assertThat(result.currentVersion()).isZero();
        assertThat(documentService.listVersions("author", pending.id())).isEmpty();
        assertThat(documentService.listAccessibleDocuments("author")).hasSize(1);
        assertThat(suggestionService.listSuggestions("author", pending.id())).extracting(SuggestionDto::status)
                .containsExactly(SuggestionStatus.APPLIED);
    }

    @Test
    @DisplayName("P2-27: applying a suggestion without DOCUMENT:UPDATE is denied and content stays")
    void shouldDenyApply_whenUserLacksUpdatePermission() {
        SuggestionDto suggestion = suggestionService.addSuggestion("reviewer", pending.id(), CHANGED, "Clearer");

        assertThatThrownBy(() -> suggestionService.applySuggestion("reviewer", suggestion.id()))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(documentService.getDocument("author", pending.id()).content()).isEqualTo(ORIGINAL);
    }
}
