package org.codekraken.doc4ai.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.codekraken.doc4ai.Phase2TestSupport;
import org.codekraken.doc4ai.docgroup.dto.DocGroupDto;
import org.codekraken.doc4ai.document.domain.DestinationType;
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
import org.springframework.security.access.AccessDeniedException;

class SharingServiceTests extends Phase2TestSupport {

    private DocumentTypeDto type;

    @BeforeEach
    void setUp() {
        type = docType();
        userWithoutGrants("owner");
    }

    @Test
    @DisplayName("P2-36: sharing a private document into a DIRECT workspace publishes it")
    void shouldPublish_whenSharedIntoDirectWorkspace() {
        WorkspaceDto ws = workspace(PublishingMode.DIRECT);
        allow("owner", Scope.workspace(ws.id()), "DOCUMENT", "CREATE", "VIEW");
        DocumentDto doc = createDoc("owner", type.id(), privateRoot(), "Notes");

        DocumentDto shared = sharingService.shareDocument("owner", doc.id(), inWorkspace(ws.id()));

        assertThat(shared.status()).isEqualTo(DocumentStatus.PUBLISHED);
        assertThat(shared.destination().type()).isEqualTo(DestinationType.WORKSPACE);
        assertThat(shared.destination().id()).isEqualTo(ws.id());
    }

    @Test
    @DisplayName("P2-36: sharing into an APPROVAL doc group waits for review - no bypass")
    void shouldBePending_whenSharedIntoApprovalDocGroup() {
        WorkspaceDto ws = workspace(PublishingMode.DIRECT);
        DocGroupDto group = docGroup(ws.id(), "Careful", PublishingMode.APPROVAL);
        allow("owner", Scope.docGroup(group.id()), "DOCUMENT", "CREATE", "VIEW");
        DocumentDto doc = createDoc("owner", type.id(), privateRoot(), "Notes");

        DocumentDto shared = sharingService.shareDocument("owner", doc.id(), inDocGroup(group.id()));

        assertThat(shared.status()).isEqualTo(DocumentStatus.PENDING_REVIEW);
        assertThat(shared.currentVersion()).isZero();
        assertThat(shared.destination().id()).isEqualTo(group.id());
    }

    @Test
    @DisplayName("P2-36: sharing without DOCUMENT:CREATE in the destination is denied and doc stays private")
    void shouldDenyShare_whenUserLacksCreateInDestination() {
        WorkspaceDto ws = workspace(PublishingMode.DIRECT);
        DocumentDto doc = createDoc("owner", type.id(), privateRoot(), "Notes");

        assertThatThrownBy(() -> sharingService.shareDocument("owner", doc.id(), inWorkspace(ws.id())))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(documentService.getDocument("owner", doc.id()).status()).isEqualTo(DocumentStatus.PRIVATE);
    }

    @Test
    @DisplayName("P2-37: sharing a private group into a doc group moves its documents through that group's workflow")
    void shouldPlaceDocumentsInDocGroup_whenPrivateGroupSharedIntoDocGroup() {
        WorkspaceDto ws = workspace(PublishingMode.DIRECT);
        DocGroupDto group = docGroup(ws.id(), "Team", PublishingMode.APPROVAL);
        allow("owner", Scope.docGroup(group.id()), "DOCUMENT", "CREATE", "VIEW");
        PrivateGroupDto drafts = privateGroupService.createPrivateGroup("owner", "Drafts");
        createDoc("owner", type.id(), inPrivateGroup(drafts.id()), "One");
        createDoc("owner", type.id(), inPrivateGroup(drafts.id()), "Two");

        List<DocumentDto> shared = sharingService.sharePrivateGroup("owner", drafts.id(), inDocGroup(group.id()));

        assertThat(shared).extracting(DocumentDto::title).containsExactlyInAnyOrder("One", "Two");
        assertThat(shared).allMatch(doc -> doc.destination().type() == DestinationType.DOC_GROUP
                && doc.destination().id() == group.id()
                && doc.status() == DocumentStatus.PENDING_REVIEW);
    }

    @Test
    @DisplayName("P2-37: sharing a private group into a workspace creates a doc group of the same name holding the documents")
    void shouldCreateSameNamedDocGroup_whenPrivateGroupSharedIntoWorkspace() {
        WorkspaceDto ws = workspace(PublishingMode.DIRECT);
        allow("owner", Scope.workspace(ws.id()), "DOCUMENT", "CREATE", "VIEW");
        allow("owner", Scope.workspace(ws.id()), "DOC_GROUP", "CREATE", "VIEW");
        PrivateGroupDto drafts = privateGroupService.createPrivateGroup("owner", "Drafts");
        createDoc("owner", type.id(), inPrivateGroup(drafts.id()), "One");

        List<DocumentDto> shared = sharingService.sharePrivateGroup("owner", drafts.id(), inWorkspace(ws.id()));

        DocGroupDto created = docGroupService.listDocGroups(SU, ws.id()).getFirst();
        assertThat(created.name()).isEqualTo("Drafts");
        assertThat(shared).extracting(DocumentDto::title).containsExactly("One");
        assertThat(shared.getFirst().destination().type()).isEqualTo(DestinationType.DOC_GROUP);
        assertThat(shared.getFirst().destination().id()).isEqualTo(created.id());
    }

    @Test
    @DisplayName("P2-37: sharing a private group without DOCUMENT:CREATE in the destination is denied")
    void shouldDenyShare_whenUserLacksCreateForPrivateGroup() {
        WorkspaceDto ws = workspace(PublishingMode.DIRECT);
        DocGroupDto group = docGroup(ws.id(), "Team", null);
        PrivateGroupDto drafts = privateGroupService.createPrivateGroup("owner", "Drafts");
        DocumentDto doc = createDoc("owner", type.id(), inPrivateGroup(drafts.id()), "One");

        assertThatThrownBy(() -> sharingService.sharePrivateGroup("owner", drafts.id(), inDocGroup(group.id())))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(documentService.getDocument("owner", doc.id()).status()).isEqualTo(DocumentStatus.PRIVATE);
    }
}
