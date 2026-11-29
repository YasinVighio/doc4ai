package org.codekraken.doc4ai.user;

import static org.assertj.core.api.Assertions.assertThat;

import org.codekraken.doc4ai.Phase2TestSupport;
import org.codekraken.doc4ai.document.domain.DocumentStatus;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.doctype.dto.DocumentTypeDto;
import org.codekraken.doc4ai.privategroup.dto.PrivateGroupDto;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.workspace.domain.PublishingMode;
import org.codekraken.doc4ai.workspace.dto.WorkspaceDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class UserDeletionWithDocumentsTests extends Phase2TestSupport {

    private DocumentTypeDto type;
    private WorkspaceDto directWs;
    private WorkspaceDto approvalWs;

    @BeforeEach
    void setUp() {
        type = docType();
        directWs = workspace(PublishingMode.DIRECT);
        approvalWs = workspace(PublishingMode.APPROVAL);
        allow("leaver", Scope.workspace(directWs.id()), "DOCUMENT", "CREATE", "VIEW");
        allow("leaver", Scope.workspace(approvalWs.id()), "DOCUMENT", "CREATE", "VIEW");
        allow("approver", Scope.workspace(approvalWs.id()), "DOCUMENT", "APPROVE", "VIEW");
    }

    private int documentRows(long id) {
        return jdbc.queryForObject("select count(*) from document where id = ?", Integer.class, id);
    }

    @Test
    @DisplayName("P2-33: deleting a user deletes their private documents")
    void shouldDeletePrivateDocuments_whenUserDeleted() {
        DocumentDto privateDoc = createDoc("leaver", type.id(), privateRoot(), "Private");

        userService.deleteUser(SU, userId("leaver"));

        assertThat(documentRows(privateDoc.id())).isZero();
    }

    @Test
    @DisplayName("P2-33: deleting a user deletes their private groups together with the documents inside")
    void shouldDeletePrivateGroupsWithDocuments_whenUserDeleted() {
        PrivateGroupDto drafts = privateGroupService.createPrivateGroup("leaver", "Drafts");
        DocumentDto inside = createDoc("leaver", type.id(), inPrivateGroup(drafts.id()), "Inside");

        userService.deleteUser(SU, userId("leaver"));

        assertThat(documentRows(inside.id())).isZero();
        assertThat(jdbc.queryForObject("select count(*) from private_group where id = ?", Integer.class,
                drafts.id())).isZero();
    }

    @Test
    @DisplayName("P2-33: organisation documents remain and keep the author's username")
    void shouldKeepOrganisationDocuments_whenAuthorDeleted() {
        DocumentDto published = createDoc("leaver", type.id(), inWorkspace(directWs.id()), "Published");

        userService.deleteUser(SU, userId("leaver"));

        DocumentDto kept = documentService.getDocument(SU, published.id());
        assertThat(kept.status()).isEqualTo(DocumentStatus.PUBLISHED);
        assertThat(kept.authorUsername()).isEqualTo("leaver");
        assertThat(kept.content()).isEqualTo(ORIGINAL);
    }

    @Test
    @DisplayName("P2-33: a pending document of a deleted author can still be approved")
    void shouldStayApprovable_whenAuthorOfPendingDocumentDeleted() {
        DocumentDto pending = createDoc("leaver", type.id(), inWorkspace(approvalWs.id()), "Pending");

        userService.deleteUser(SU, userId("leaver"));
        DocumentDto approved = documentService.approveDocument("approver", pending.id());

        assertThat(approved.status()).isEqualTo(DocumentStatus.PUBLISHED);
        assertThat(approved.authorUsername()).isEqualTo("leaver");
    }

    @Test
    @DisplayName("P2-33: other users' private documents are untouched")
    void shouldKeepOtherUsersPrivateDocuments_whenUserDeleted() {
        userWithoutGrants("stayer");
        DocumentDto stayersDoc = createDoc("stayer", type.id(), privateRoot(), "Stayer's");

        userService.deleteUser(SU, userId("leaver"));

        assertThat(documentService.getDocument("stayer", stayersDoc.id()).title()).isEqualTo("Stayer's");
    }
}
