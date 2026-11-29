package org.codekraken.doc4ai.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Set;

import org.codekraken.doc4ai.Phase2TestSupport;
import org.codekraken.doc4ai.document.domain.DocumentStatus;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.document.dto.UpdateDocumentRequest;
import org.codekraken.doc4ai.document.dto.VersionDto;
import org.codekraken.doc4ai.document.exception.InvalidDocumentStateException;
import org.codekraken.doc4ai.doctype.dto.DocumentTypeDto;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.workspace.domain.PublishingMode;
import org.codekraken.doc4ai.workspace.dto.WorkspaceDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

class DocumentUpdateTests extends Phase2TestSupport {

    private DocumentTypeDto type;

    @BeforeEach
    void setUp() {
        type = docType();
    }

    private UpdateDocumentRequest change() {
        return new UpdateDocumentRequest("Updated title", type.id(), CHANGED, Set.of("new"));
    }

    private WorkspaceDto workspaceWithEditor(PublishingMode mode) {
        WorkspaceDto ws = workspace(mode);
        allow("editor", Scope.workspace(ws.id()), "DOCUMENT", "CREATE", "UPDATE", "VIEW");
        return ws;
    }

    @Test
    @DisplayName("P2-16: updating a pending document changes it in place without creating a version")
    void shouldUpdateInPlace_whenDocumentIsPending() {
        WorkspaceDto ws = workspaceWithEditor(PublishingMode.APPROVAL);
        DocumentDto doc = createDoc("editor", type.id(), inWorkspace(ws.id()), "Draft");

        DocumentDto updated = documentService.updateDocument("editor", doc.id(), change());

        assertThat(updated.status()).isEqualTo(DocumentStatus.PENDING_REVIEW);
        assertThat(updated.title()).isEqualTo("Updated title");
        assertThat(updated.content()).isEqualTo(CHANGED);
        assertThat(updated.currentVersion()).isZero();
        assertThat(documentService.listVersions("editor", doc.id())).isEmpty();
    }

    @Test
    @DisplayName("P2-17: updating a published document in a DIRECT destination creates version 2 and keeps version 1")
    void shouldCreateNewVersion_whenPublishedInDirectDestination() {
        WorkspaceDto ws = workspaceWithEditor(PublishingMode.DIRECT);
        DocumentDto doc = createDoc("editor", type.id(), inWorkspace(ws.id()), "Guide");

        DocumentDto updated = documentService.updateDocument("editor", doc.id(), change());

        assertThat(updated.currentVersion()).isEqualTo(2);
        assertThat(updated.content()).isEqualTo(CHANGED);
        assertThat(updated.status()).isEqualTo(DocumentStatus.PUBLISHED);
        assertThat(documentService.listVersions("editor", doc.id())).extracting(VersionDto::number)
                .containsExactlyInAnyOrder(1, 2);
        assertThat(documentService.getVersion("editor", doc.id(), 1).content()).isEqualTo(ORIGINAL);
        assertThat(documentService.getVersion("editor", doc.id(), 2).content()).isEqualTo(CHANGED);
        assertThat(documentService.getVersion("editor", doc.id(), 2).createdBy()).isEqualTo("editor");
    }

    @Test
    @DisplayName("P2-17: updating without DOCUMENT:UPDATE is denied and content stays")
    void shouldDenyUpdate_whenUserLacksUpdatePermission() {
        WorkspaceDto ws = workspace(PublishingMode.DIRECT);
        DocumentDto doc = createDoc(SU, type.id(), inWorkspace(ws.id()), "Guide");
        allow("reader", Scope.workspace(ws.id()), "DOCUMENT", "VIEW");

        assertThatThrownBy(() -> documentService.updateDocument("reader", doc.id(), change()))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(documentService.getDocument(SU, doc.id()).content()).isEqualTo(ORIGINAL);
    }

    @Test
    @DisplayName("P2-18: update without APPROVE in an APPROVAL destination is staged; published content and version stay")
    void shouldStageUpdate_whenApprovalDestinationAndNoApprovePermission() {
        WorkspaceDto ws = workspaceWithEditor(PublishingMode.APPROVAL);
        DocumentDto doc = createDoc("editor", type.id(), inWorkspace(ws.id()), "Guide");
        documentService.approveDocument(SU, doc.id());

        DocumentDto updated = documentService.updateDocument("editor", doc.id(), change());

        assertThat(updated.stagedContent()).isEqualTo(CHANGED);
        assertThat(updated.content()).isEqualTo(ORIGINAL);
        assertThat(updated.currentVersion()).isEqualTo(1);
        assertThat(updated.status()).isEqualTo(DocumentStatus.PUBLISHED);
        assertThat(documentService.listVersions("editor", doc.id())).hasSize(1);
    }

    @Test
    @DisplayName("P2-19: update by a user with DOCUMENT:APPROVE publishes a new version directly")
    void shouldCreateVersionDirectly_whenUpdaterMayApprove() {
        WorkspaceDto ws = workspace(PublishingMode.APPROVAL);
        allow("lead", Scope.workspace(ws.id()), "DOCUMENT", "UPDATE", "APPROVE", "VIEW");
        DocumentDto doc = createDoc(SU, type.id(), inWorkspace(ws.id()), "Guide");
        documentService.approveDocument(SU, doc.id());

        DocumentDto updated = documentService.updateDocument("lead", doc.id(), change());

        assertThat(updated.currentVersion()).isEqualTo(2);
        assertThat(updated.content()).isEqualTo(CHANGED);
        assertThat(updated.stagedContent()).isNull();
    }

    @Test
    @DisplayName("P2-24: a rejected document cannot be updated")
    void shouldRefuseUpdate_whenDocumentIsRejected() {
        WorkspaceDto ws = workspaceWithEditor(PublishingMode.APPROVAL);
        DocumentDto doc = createDoc("editor", type.id(), inWorkspace(ws.id()), "Draft");
        documentService.rejectDocument(SU, doc.id());

        assertThatThrownBy(() -> documentService.updateDocument("editor", doc.id(), change()))
                .isInstanceOf(InvalidDocumentStateException.class);
        assertThat(documentService.getDocument("editor", doc.id()).content()).isEqualTo(ORIGINAL);
    }

    @Test
    @DisplayName("P2-24: a rejected document cannot be resubmitted for review via approval")
    void shouldRefuseApproval_whenDocumentIsRejected() {
        WorkspaceDto ws = workspaceWithEditor(PublishingMode.APPROVAL);
        DocumentDto doc = createDoc("editor", type.id(), inWorkspace(ws.id()), "Draft");
        documentService.rejectDocument(SU, doc.id());

        assertThatThrownBy(() -> documentService.approveDocument(SU, doc.id()))
                .isInstanceOf(InvalidDocumentStateException.class);
    }
}
