package org.codekraken.doc4ai.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.codekraken.doc4ai.Phase2TestSupport;
import org.codekraken.doc4ai.docgroup.dto.DocGroupDto;
import org.codekraken.doc4ai.document.domain.DestinationType;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.document.exception.DocumentNotFoundException;
import org.codekraken.doc4ai.doctype.dto.DocumentTypeDto;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.workspace.domain.PublishingMode;
import org.codekraken.doc4ai.workspace.dto.WorkspaceDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

class DocumentDeleteAndMoveTests extends Phase2TestSupport {

    private DocumentTypeDto type;
    private WorkspaceDto ws;
    private DocGroupDto group;
    private DocumentDto published;

    @BeforeEach
    void setUp() {
        type = docType();
        ws = workspace(PublishingMode.DIRECT);
        group = docGroup(ws.id(), "Team", null);
        published = createDoc(SU, type.id(), inWorkspace(ws.id()), "Guide");
    }

    @Test
    @DisplayName("P2-28: user with DOCUMENT:DELETE permanently deletes a published document with its versions")
    void shouldDeletePublishedDocumentPermanently_whenUserMayDelete() {
        allow("remover", Scope.workspace(ws.id()), "DOCUMENT", "DELETE", "VIEW");

        documentService.deleteDocument("remover", published.id());

        assertThatThrownBy(() -> documentService.getDocument(SU, published.id()))
                .isInstanceOf(DocumentNotFoundException.class);
        assertThatThrownBy(() -> documentService.listVersions(SU, published.id()))
                .isInstanceOf(DocumentNotFoundException.class);
        assertThat(documentService.listAccessibleDocuments(SU)).extracting(DocumentDto::id)
                .doesNotContain(published.id());
    }

    @Test
    @DisplayName("P2-28: DOCUMENT:UPDATE alone does not allow deleting")
    void shouldDenyDelete_whenUserOnlyMayUpdate() {
        allow("editor", Scope.workspace(ws.id()), "DOCUMENT", "UPDATE", "VIEW");

        assertThatThrownBy(() -> documentService.deleteDocument("editor", published.id()))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(documentService.getDocument(SU, published.id()).title()).isEqualTo("Guide");
    }

    @Test
    @DisplayName("P2-35: document moves from workspace level into a doc group")
    void shouldMoveIntoDocGroup_whenUserMayUpdateSourceAndCreateDestination() {
        allow("mover", Scope.workspace(ws.id()), "DOCUMENT", "UPDATE", "VIEW");
        allow("mover", Scope.docGroup(group.id()), "DOCUMENT", "CREATE", "VIEW");

        DocumentDto moved = documentService.moveDocument("mover", published.id(), inDocGroup(group.id()));

        assertThat(moved.destination().type()).isEqualTo(DestinationType.DOC_GROUP);
        assertThat(moved.destination().id()).isEqualTo(group.id());
        assertThat(documentService.listDocuments(SU, inWorkspace(ws.id()))).isEmpty();
        assertThat(documentService.listDocuments(SU, inDocGroup(group.id()))).extracting(DocumentDto::id)
                .containsExactly(published.id());
    }

    @Test
    @DisplayName("P2-35: document moves from a doc group back to workspace level")
    void shouldMoveBackToWorkspace_whenUserHasRequiredPermissions() {
        DocumentDto inGroup = createDoc(SU, type.id(), inDocGroup(group.id()), "Grouped");
        allow("mover", Scope.docGroup(group.id()), "DOCUMENT", "UPDATE", "VIEW");
        allow("mover", Scope.workspace(ws.id()), "DOCUMENT", "CREATE");

        DocumentDto moved = documentService.moveDocument("mover", inGroup.id(), inWorkspace(ws.id()));

        assertThat(moved.destination().type()).isEqualTo(DestinationType.WORKSPACE);
        assertThat(moved.destination().id()).isEqualTo(ws.id());
    }

    @Test
    @DisplayName("P2-35: move without DOCUMENT:CREATE in the destination is denied and the document stays")
    void shouldDenyMove_whenUserLacksCreateInDestination() {
        allow("mover", Scope.workspace(ws.id()), "DOCUMENT", "UPDATE", "VIEW");
        allow("mover", Scope.docGroup(group.id()), "DOCUMENT", "VIEW");

        assertThatThrownBy(() -> documentService.moveDocument("mover", published.id(), inDocGroup(group.id())))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(documentService.getDocument(SU, published.id()).destination().type())
                .isEqualTo(DestinationType.WORKSPACE);
    }

    @Test
    @DisplayName("P2-35: move without DOCUMENT:UPDATE on the source is denied")
    void shouldDenyMove_whenUserLacksUpdateOnSource() {
        allow("mover", Scope.workspace(ws.id()), "DOCUMENT", "VIEW");
        allow("mover", Scope.docGroup(group.id()), "DOCUMENT", "CREATE");

        assertThatThrownBy(() -> documentService.moveDocument("mover", published.id(), inDocGroup(group.id())))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(documentService.getDocument(SU, published.id()).destination().type())
                .isEqualTo(DestinationType.WORKSPACE);
    }
}
