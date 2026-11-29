package org.codekraken.doc4ai.privategroup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Set;

import org.codekraken.doc4ai.Phase2TestSupport;
import org.codekraken.doc4ai.document.domain.DestinationType;
import org.codekraken.doc4ai.document.domain.DocumentStatus;
import org.codekraken.doc4ai.document.dto.CreateDocumentRequest;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.document.dto.UpdateDocumentRequest;
import org.codekraken.doc4ai.document.exception.DocumentNotFoundException;
import org.codekraken.doc4ai.doctype.dto.DocumentTypeDto;
import org.codekraken.doc4ai.privategroup.dto.PrivateGroupDto;
import org.codekraken.doc4ai.privategroup.exception.PrivateGroupNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PrivateDocumentTests extends Phase2TestSupport {

    private DocumentTypeDto type;

    @BeforeEach
    void setUp() {
        createUser("Owner", "owner");
        createUser("Other", "other");
        type = docType();
    }

    @Test
    @DisplayName("P2-8: owner creates and reads a private document that is not published")
    void shouldCreatePrivateDocument_whenOwnerCreates() {
        DocumentDto created = createDoc("owner", type.id(), privateRoot(), "My notes");

        DocumentDto read = documentService.getDocument("owner", created.id());

        assertThat(read.title()).isEqualTo("My notes");
        assertThat(read.status()).isEqualTo(DocumentStatus.PRIVATE);
        assertThat(read.destination().type()).isEqualTo(DestinationType.PRIVATE);
        assertThat(read.authorUsername()).isEqualTo("owner");
    }

    @Test
    @DisplayName("P2-8: owner updates a private document in place")
    void shouldUpdatePrivateDocument_whenOwnerUpdates() {
        DocumentDto created = createDoc("owner", type.id(), privateRoot(), "My notes");

        DocumentDto updated = documentService.updateDocument("owner", created.id(),
                new UpdateDocumentRequest("Better notes", type.id(), CHANGED, Set.of()));

        assertThat(updated.title()).isEqualTo("Better notes");
        assertThat(updated.content()).isEqualTo(CHANGED);
        assertThat(updated.status()).isEqualTo(DocumentStatus.PRIVATE);
    }

    @Test
    @DisplayName("P2-8: owner deletes a private document")
    void shouldDeletePrivateDocument_whenOwnerDeletes() {
        DocumentDto created = createDoc("owner", type.id(), privateRoot(), "My notes");

        documentService.deleteDocument("owner", created.id());

        assertThatThrownBy(() -> documentService.getDocument("owner", created.id()))
                .isInstanceOf(DocumentNotFoundException.class);
    }

    @Test
    @DisplayName("P2-8: other users and even the Super User cannot see a private document")
    void shouldHidePrivateDocument_whenViewerIsNotOwner() {
        DocumentDto created = createDoc("owner", type.id(), privateRoot(), "My notes");

        assertThatThrownBy(() -> documentService.getDocument("other", created.id()))
                .isInstanceOf(DocumentNotFoundException.class);
        assertThatThrownBy(() -> documentService.getDocument(SU, created.id()))
                .isInstanceOf(DocumentNotFoundException.class);
        assertThat(documentService.listAccessibleDocuments("other")).isEmpty();
    }

    @Test
    @DisplayName("P2-8: others cannot update or delete a private document")
    void shouldRefuseUpdateAndDelete_whenUserIsNotOwner() {
        DocumentDto created = createDoc("owner", type.id(), privateRoot(), "My notes");

        assertThatThrownBy(() -> documentService.updateDocument("other", created.id(),
                new UpdateDocumentRequest("Hijack", type.id(), CHANGED, Set.of())))
                .isInstanceOf(DocumentNotFoundException.class);
        assertThatThrownBy(() -> documentService.deleteDocument("other", created.id()))
                .isInstanceOf(DocumentNotFoundException.class);
        assertThat(documentService.getDocument("owner", created.id()).title()).isEqualTo("My notes");
    }

    @Test
    @DisplayName("P2-9: owner creates a private group, renames it and lists it")
    void shouldCreateAndRenamePrivateGroup_whenOwnerActs() {
        PrivateGroupDto group = privateGroupService.createPrivateGroup("owner", "Drafts");

        privateGroupService.renamePrivateGroup("owner", group.id(), "Ideas");

        assertThat(privateGroupService.listPrivateGroups("owner")).extracting(PrivateGroupDto::name)
                .containsExactly("Ideas");
    }

    @Test
    @DisplayName("P2-9: private documents can live inside a private group")
    void shouldHoldPrivateDocuments_whenCreatedInPrivateGroup() {
        PrivateGroupDto group = privateGroupService.createPrivateGroup("owner", "Drafts");

        DocumentDto doc = createDoc("owner", type.id(), inPrivateGroup(group.id()), "Draft 1");

        assertThat(documentService.listDocuments("owner", inPrivateGroup(group.id())))
                .extracting(DocumentDto::id).containsExactly(doc.id());
        assertThat(doc.status()).isEqualTo(DocumentStatus.PRIVATE);
    }

    @Test
    @DisplayName("P2-9: deleting a private group deletes the documents inside it")
    void shouldDeleteContainedDocuments_whenPrivateGroupDeleted() {
        PrivateGroupDto group = privateGroupService.createPrivateGroup("owner", "Drafts");
        DocumentDto doc = createDoc("owner", type.id(), inPrivateGroup(group.id()), "Draft 1");

        privateGroupService.deletePrivateGroup("owner", group.id());

        assertThat(privateGroupService.listPrivateGroups("owner")).isEmpty();
        assertThatThrownBy(() -> documentService.getDocument("owner", doc.id()))
                .isInstanceOf(DocumentNotFoundException.class);
    }

    @Test
    @DisplayName("P2-9: other users cannot see, rename or delete someone's private group")
    void shouldRefuseOtherUsers_whenPrivateGroupBelongsToSomeoneElse() {
        PrivateGroupDto group = privateGroupService.createPrivateGroup("owner", "Drafts");

        assertThat(privateGroupService.listPrivateGroups("other")).isEmpty();
        assertThatThrownBy(() -> privateGroupService.renamePrivateGroup("other", group.id(), "X"))
                .isInstanceOf(PrivateGroupNotFoundException.class);
        assertThatThrownBy(() -> privateGroupService.deletePrivateGroup("other", group.id()))
                .isInstanceOf(PrivateGroupNotFoundException.class);
        assertThat(privateGroupService.listPrivateGroups("owner")).hasSize(1);
    }

    @Test
    @DisplayName("P2-9: nobody can create a document inside someone else's private group")
    void shouldRefuseCreate_whenPrivateGroupBelongsToSomeoneElse() {
        PrivateGroupDto group = privateGroupService.createPrivateGroup("owner", "Drafts");

        assertThatThrownBy(() -> documentService.createDocument("other",
                new CreateDocumentRequest("Sneaky", type.id(), ORIGINAL, Set.of(), inPrivateGroup(group.id()))))
                .isInstanceOf(PrivateGroupNotFoundException.class);
    }
}
