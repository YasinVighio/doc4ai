package org.codekraken.doc4ai.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Set;

import org.codekraken.doc4ai.Phase2TestSupport;
import org.codekraken.doc4ai.docgroup.dto.DocGroupDto;
import org.codekraken.doc4ai.document.domain.DestinationType;
import org.codekraken.doc4ai.document.domain.DocumentStatus;
import org.codekraken.doc4ai.document.dto.CreateDocumentRequest;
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

class DocumentCreationTests extends Phase2TestSupport {

    private DocumentTypeDto type;

    @BeforeEach
    void setUp() {
        type = docType();
    }

    @Test
    @DisplayName("P2-10: document created in a DIRECT workspace is published as version 1")
    void shouldPublishAsVersionOne_whenWorkspaceIsDirect() {
        WorkspaceDto ws = workspace(PublishingMode.DIRECT);
        allow("author", Scope.workspace(ws.id()), "DOCUMENT", "CREATE", "VIEW");

        DocumentDto doc = createDoc("author", type.id(), inWorkspace(ws.id()), "Guide");

        assertThat(doc.status()).isEqualTo(DocumentStatus.PUBLISHED);
        assertThat(doc.currentVersion()).isEqualTo(1);
        assertThat(doc.content()).isEqualTo(ORIGINAL);
        assertThat(doc.authorUsername()).isEqualTo("author");
        assertThat(doc.documentTypeName()).isEqualTo("Guide");
        assertThat(documentService.listVersions("author", doc.id())).hasSize(1);
    }

    @Test
    @DisplayName("P2-11: document created in an APPROVAL workspace waits for review without a published version")
    void shouldBePendingReview_whenWorkspaceIsApproval() {
        WorkspaceDto ws = workspace(PublishingMode.APPROVAL);
        allow("author", Scope.workspace(ws.id()), "DOCUMENT", "CREATE", "VIEW");

        DocumentDto doc = createDoc("author", type.id(), inWorkspace(ws.id()), "Guide");

        assertThat(doc.status()).isEqualTo(DocumentStatus.PENDING_REVIEW);
        assertThat(doc.currentVersion()).isZero();
        assertThat(documentService.listVersions("author", doc.id())).isEmpty();
    }

    @Test
    @DisplayName("P2-12: creating without DOCUMENT:CREATE in the destination is denied")
    void shouldDenyCreate_whenUserLacksCreatePermission() {
        WorkspaceDto ws = workspace(PublishingMode.DIRECT);
        WorkspaceDto other = workspace(PublishingMode.DIRECT);
        allow("author", Scope.workspace(other.id()), "DOCUMENT", "CREATE");

        assertThatThrownBy(() -> createDoc("author", type.id(), inWorkspace(ws.id()), "Guide"))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("P2-12: doc group with DIRECT mode publishes even when the workspace requires approval")
    void shouldPublish_whenDocGroupIsDirectInApprovalWorkspace() {
        WorkspaceDto ws = workspace(PublishingMode.APPROVAL);
        DocGroupDto group = docGroup(ws.id(), "Fast", PublishingMode.DIRECT);
        allow("author", Scope.docGroup(group.id()), "DOCUMENT", "CREATE");

        DocumentDto doc = createDoc("author", type.id(), inDocGroup(group.id()), "Guide");

        assertThat(doc.status()).isEqualTo(DocumentStatus.PUBLISHED);
        assertThat(doc.destination().type()).isEqualTo(DestinationType.DOC_GROUP);
    }

    @Test
    @DisplayName("P2-12: doc group with APPROVAL mode requires review even when the workspace is DIRECT")
    void shouldBePending_whenDocGroupIsApprovalInDirectWorkspace() {
        WorkspaceDto ws = workspace(PublishingMode.DIRECT);
        DocGroupDto group = docGroup(ws.id(), "Careful", PublishingMode.APPROVAL);
        allow("author", Scope.docGroup(group.id()), "DOCUMENT", "CREATE");

        DocumentDto doc = createDoc("author", type.id(), inDocGroup(group.id()), "Guide");

        assertThat(doc.status()).isEqualTo(DocumentStatus.PENDING_REVIEW);
    }

    @Test
    @DisplayName("P2-12: doc group without own mode follows the workspace mode")
    void shouldFollowWorkspaceMode_whenDocGroupHasNone() {
        WorkspaceDto ws = workspace(PublishingMode.APPROVAL);
        DocGroupDto group = docGroup(ws.id(), "Inheriting", null);
        allow("author", Scope.docGroup(group.id()), "DOCUMENT", "CREATE");

        DocumentDto doc = createDoc("author", type.id(), inDocGroup(group.id()), "Guide");

        assertThat(doc.status()).isEqualTo(DocumentStatus.PENDING_REVIEW);
    }

    @Test
    @DisplayName("P2-13: viewing a published document needs DOCUMENT:VIEW in its scope")
    void shouldReturnDocument_whenUserMayView() {
        WorkspaceDto ws = workspace(PublishingMode.DIRECT);
        DocumentDto doc = createDoc(SU, type.id(), inWorkspace(ws.id()), "Guide");
        allow("reader", Scope.workspace(ws.id()), "DOCUMENT", "VIEW");

        assertThat(documentService.getDocument("reader", doc.id()).title()).isEqualTo("Guide");
    }

    @Test
    @DisplayName("P2-13: without view permission the document appears not to exist")
    void shouldReportNotFound_whenUserMayNotView() {
        WorkspaceDto ws = workspace(PublishingMode.DIRECT);
        DocumentDto doc = createDoc(SU, type.id(), inWorkspace(ws.id()), "Guide");
        allow("outsider", Scope.global(), "DOCUMENT_TYPE", "VIEW");

        assertThatThrownBy(() -> documentService.getDocument("outsider", doc.id()))
                .isInstanceOf(DocumentNotFoundException.class);
    }

    @Test
    @DisplayName("P2-13: missing document id is reported as not found")
    void shouldReportNotFound_whenDocumentDoesNotExist() {
        assertThatThrownBy(() -> documentService.getDocument(SU, 987_654L))
                .isInstanceOf(DocumentNotFoundException.class);
    }

    @Test
    @DisplayName("P2-14: list returns only documents the user may view, including own private ones")
    void shouldListOnlyViewableDocuments() {
        WorkspaceDto visibleWs = workspace(PublishingMode.DIRECT);
        WorkspaceDto hiddenWs = workspace(PublishingMode.DIRECT);
        DocGroupDto hiddenGroup = docGroup(visibleWs.id(), "Hidden", null);
        DocumentDto visible = createDoc(SU, type.id(), inWorkspace(visibleWs.id()), "Visible");
        createDoc(SU, type.id(), inWorkspace(hiddenWs.id()), "Other workspace");
        allow("reader", Scope.workspace(visibleWs.id()), "DOCUMENT", "VIEW");
        allow("reader", Scope.docGroup(hiddenGroup.id()), "DOCUMENT", "CREATE");
        DocumentDto mine = createDoc("reader", type.id(), privateRoot(), "Mine");
        DocumentDto inHiddenGroup = createDoc(SU, type.id(), inDocGroup(hiddenGroup.id()), "In hidden group");

        assertThat(documentService.listAccessibleDocuments("reader")).extracting(DocumentDto::id)
                .containsExactlyInAnyOrder(visible.id(), mine.id())
                .doesNotContain(inHiddenGroup.id());
    }

    @Test
    @DisplayName("P2-14: listing a destination returns only the documents in it that the user may view")
    void shouldListDestinationDocuments_whenUserMayView() {
        WorkspaceDto ws = workspace(PublishingMode.DIRECT);
        DocGroupDto group = docGroup(ws.id(), "Team", null);
        DocumentDto inWs = createDoc(SU, type.id(), inWorkspace(ws.id()), "Ws doc");
        createDoc(SU, type.id(), inDocGroup(group.id()), "Group doc");
        allow("reader", Scope.workspace(ws.id()), "DOCUMENT", "VIEW");

        assertThat(documentService.listDocuments("reader", inWorkspace(ws.id()))).extracting(DocumentDto::id)
                .containsExactly(inWs.id());
    }

    @Test
    @DisplayName("P2-15: tags are trimmed, lower-cased and de-duplicated, and stored on the document")
    void shouldNormaliseTags_whenCreatingDocument() {
        WorkspaceDto ws = workspace(PublishingMode.DIRECT);

        DocumentDto doc = documentService.createDocument(SU, new CreateDocumentRequest("Tagged", type.id(),
                ORIGINAL, Set.of("  Java ", "JAVA", "Spring"), inWorkspace(ws.id())));

        assertThat(doc.tags()).containsExactlyInAnyOrder("java", "spring");
        assertThat(documentService.getDocument(SU, doc.id()).tags()).containsExactlyInAnyOrder("java", "spring");
    }
}
