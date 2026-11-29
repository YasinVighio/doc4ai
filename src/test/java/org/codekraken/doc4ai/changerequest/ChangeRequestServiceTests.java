package org.codekraken.doc4ai.changerequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Set;

import org.codekraken.doc4ai.Phase2TestSupport;
import org.codekraken.doc4ai.changerequest.domain.ChangeRequestStatus;
import org.codekraken.doc4ai.changerequest.domain.RecipientType;
import org.codekraken.doc4ai.changerequest.dto.ChangeRequestDto;
import org.codekraken.doc4ai.changerequest.dto.SubmitChangeRequest;
import org.codekraken.doc4ai.changerequest.exception.InvalidRecipientException;
import org.codekraken.doc4ai.docgroup.dto.DocGroupDto;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.document.dto.UpdateDocumentRequest;
import org.codekraken.doc4ai.document.exception.InvalidDocumentStateException;
import org.codekraken.doc4ai.doctype.dto.DocumentTypeDto;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.workspace.domain.PublishingMode;
import org.codekraken.doc4ai.workspace.dto.WorkspaceDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

class ChangeRequestServiceTests extends Phase2TestSupport {

    private DocumentTypeDto type;
    private WorkspaceDto ws;
    private DocGroupDto group;
    private DocumentDto wsDoc;
    private DocumentDto groupDoc;

    @BeforeEach
    void setUp() {
        type = docType();
        ws = workspace(PublishingMode.DIRECT);
        group = docGroup(ws.id(), "Team", null);
        wsDoc = createDoc(SU, type.id(), inWorkspace(ws.id()), "Workspace doc");
        groupDoc = createDoc(SU, type.id(), inDocGroup(group.id()), "Group doc");
        allow("submitter", Scope.workspace(ws.id()), "DOCUMENT", "VIEW", "SUBMIT_CHANGE_REQUEST");
        allow("assignee", Scope.workspace(ws.id()), "DOCUMENT", "VIEW", "UPDATE");
        allow("assignee2", Scope.workspace(ws.id()), "DOCUMENT", "VIEW", "UPDATE");
        allow("assigner", Scope.workspace(ws.id()), "DOCUMENT", "VIEW", "ASSIGN_CHANGE_REQUEST");
        allow("readonly", Scope.workspace(ws.id()), "DOCUMENT", "VIEW");
    }

    private ChangeRequestDto submitToUser(String recipient) {
        return changeRequestService.submit("submitter", wsDoc.id(),
                new SubmitChangeRequest("Please fix typos", RecipientType.USER, userId(recipient)));
    }

    @Test
    @DisplayName("P2-29: change request to a user with UPDATE is assigned to that user, content unchanged")
    void shouldAssignToRecipient_whenRecipientMayUpdate() {
        ChangeRequestDto cr = submitToUser("assignee");

        assertThat(cr.status()).isEqualTo(ChangeRequestStatus.CHANGE_REQUESTED);
        assertThat(cr.assigneeUserId()).isEqualTo(userId("assignee"));
        assertThat(cr.recipientType()).isEqualTo(RecipientType.USER);
        assertThat(cr.documentId()).isEqualTo(wsDoc.id());
        assertThat(cr.message()).isEqualTo("Please fix typos");
        assertThat(documentService.getDocument(SU, wsDoc.id()).content()).isEqualTo(ORIGINAL);
        assertThat(changeRequestService.list("submitter", wsDoc.id())).extracting(ChangeRequestDto::id)
                .containsExactly(cr.id());
    }

    @Test
    @DisplayName("P2-29: change request to a user without UPDATE is refused")
    void shouldRefuse_whenRecipientLacksUpdate() {
        assertThatThrownBy(() -> submitToUser("readonly")).isInstanceOf(InvalidRecipientException.class);
        assertThat(changeRequestService.list(SU, wsDoc.id())).isEmpty();
    }

    @Test
    @DisplayName("P2-29: submitting without DOCUMENT:SUBMIT_CHANGE_REQUEST is denied")
    void shouldDenySubmit_whenUserLacksPermission() {
        assertThatThrownBy(() -> changeRequestService.submit("readonly", wsDoc.id(),
                new SubmitChangeRequest("x", RecipientType.USER, userId("assignee"))))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("P2-29: change requests exist only for published documents")
    void shouldRefuseSubmit_whenDocumentIsNotPublished() {
        WorkspaceDto approvalWs = workspace(PublishingMode.APPROVAL);
        allow("submitter", Scope.workspace(approvalWs.id()), "DOCUMENT", "VIEW", "SUBMIT_CHANGE_REQUEST");
        DocumentDto pending = createDoc(SU, type.id(), inWorkspace(approvalWs.id()), "Pending");

        assertThatThrownBy(() -> changeRequestService.submit("submitter", pending.id(),
                new SubmitChangeRequest("x", RecipientType.USER, userId("assignee"))))
                .isInstanceOf(InvalidDocumentStateException.class);
    }

    @Test
    @DisplayName("P2-30: doc group change request stays unassigned in the pool of users who may update")
    void shouldStayInPool_whenRecipientIsDocGroup() {
        allow("groupEditor", Scope.docGroup(group.id()), "DOCUMENT", "VIEW", "UPDATE");
        allow("groupReader", Scope.docGroup(group.id()), "DOCUMENT", "VIEW");
        allow("submitter", Scope.docGroup(group.id()), "DOCUMENT", "VIEW", "SUBMIT_CHANGE_REQUEST");

        ChangeRequestDto cr = changeRequestService.submit("submitter", groupDoc.id(),
                new SubmitChangeRequest("Review please", RecipientType.DOC_GROUP, null));

        assertThat(cr.assigneeUserId()).isNull();
        assertThat(cr.status()).isEqualTo(ChangeRequestStatus.CHANGE_REQUESTED);
        assertThat(cr.recipientType()).isEqualTo(RecipientType.DOC_GROUP);
        assertThat(changeRequestService.listUnassigned("groupEditor")).extracting(ChangeRequestDto::id)
                .contains(cr.id());
        assertThat(changeRequestService.listUnassigned("groupReader")).extracting(ChangeRequestDto::id)
                .doesNotContain(cr.id());
    }

    @Test
    @DisplayName("P2-30: workspace change request stays in the pool and being a recipient grants no rights")
    void shouldStayInPool_whenRecipientIsWorkspace() {
        ChangeRequestDto cr = changeRequestService.submit("submitter", wsDoc.id(),
                new SubmitChangeRequest("Review please", RecipientType.WORKSPACE, null));

        assertThat(cr.assigneeUserId()).isNull();
        assertThat(cr.status()).isEqualTo(ChangeRequestStatus.CHANGE_REQUESTED);
        assertThat(changeRequestService.listUnassigned("assignee")).extracting(ChangeRequestDto::id)
                .contains(cr.id());
        assertThat(changeRequestService.listUnassigned("readonly")).extracting(ChangeRequestDto::id)
                .doesNotContain(cr.id());
        assertThatThrownBy(() -> documentService.updateDocument("readonly", wsDoc.id(),
                new UpdateDocumentRequest("t", type.id(), CHANGED, Set.of())))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("P2-31: user with ASSIGN_CHANGE_REQUEST reassigns to a user with UPDATE")
    void shouldReassign_whenNewAssigneeMayUpdate() {
        ChangeRequestDto cr = submitToUser("assignee");

        ChangeRequestDto reassigned = changeRequestService.reassign("assigner", cr.id(), userId("assignee2"));

        assertThat(reassigned.assigneeUserId()).isEqualTo(userId("assignee2"));
        assertThat(reassigned.status()).isEqualTo(ChangeRequestStatus.CHANGE_REQUESTED);
    }

    @Test
    @DisplayName("P2-31: reassigning to a user without UPDATE is refused and assignee stays")
    void shouldRefuseReassign_whenNewAssigneeLacksUpdate() {
        ChangeRequestDto cr = submitToUser("assignee");

        assertThatThrownBy(() -> changeRequestService.reassign("assigner", cr.id(), userId("readonly")))
                .isInstanceOf(InvalidRecipientException.class);
        assertThat(changeRequestService.list(SU, wsDoc.id()).getFirst().assigneeUserId())
                .isEqualTo(userId("assignee"));
    }

    @Test
    @DisplayName("P2-31: reassigning without DOCUMENT:ASSIGN_CHANGE_REQUEST is denied")
    void shouldDenyReassign_whenUserLacksPermission() {
        ChangeRequestDto cr = submitToUser("assignee");

        assertThatThrownBy(() -> changeRequestService.reassign("readonly", cr.id(), userId("assignee2")))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("P2-32: assignee updates the document and completes the change request")
    void shouldComplete_whenAssigneeUpdatedDocument() {
        ChangeRequestDto cr = submitToUser("assignee");
        documentService.updateDocument("assignee", wsDoc.id(),
                new UpdateDocumentRequest("Workspace doc", type.id(), CHANGED, Set.of()));

        ChangeRequestDto completed = changeRequestService.complete("assignee", cr.id());

        assertThat(completed.status()).isEqualTo(ChangeRequestStatus.COMPLETED);
        assertThat(documentService.getDocument(SU, wsDoc.id()).content()).isEqualTo(CHANGED);
    }

    @Test
    @DisplayName("P2-32: completing without DOCUMENT:UPDATE is denied and request stays open")
    void shouldDenyComplete_whenUserLacksUpdate() {
        ChangeRequestDto cr = submitToUser("assignee");

        assertThatThrownBy(() -> changeRequestService.complete("readonly", cr.id()))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(changeRequestService.list(SU, wsDoc.id()).getFirst().status())
                .isEqualTo(ChangeRequestStatus.CHANGE_REQUESTED);
    }

    @Test
    @DisplayName("P2-34: deleting the assignee makes the request UNASSIGNED_CHANGE_REQUESTED without assignee")
    void shouldBecomeUnassigned_whenAssigneeIsDeleted() {
        ChangeRequestDto cr = submitToUser("assignee");

        userService.deleteUser(SU, userId("assignee"));

        ChangeRequestDto after = changeRequestService.list(SU, wsDoc.id()).getFirst();
        assertThat(after.id()).isEqualTo(cr.id());
        assertThat(after.status()).isEqualTo(ChangeRequestStatus.UNASSIGNED_CHANGE_REQUESTED);
        assertThat(after.assigneeUserId()).isNull();
    }

    @Test
    @DisplayName("P2-34: reassigning an unassigned request makes it CHANGE_REQUESTED again")
    void shouldBeAssignedAgain_whenUnassignedRequestIsReassigned() {
        ChangeRequestDto cr = submitToUser("assignee");
        userService.deleteUser(SU, userId("assignee"));

        ChangeRequestDto fixed = changeRequestService.reassign("assigner", cr.id(), userId("assignee2"));

        assertThat(fixed.status()).isEqualTo(ChangeRequestStatus.CHANGE_REQUESTED);
        assertThat(fixed.assigneeUserId()).isEqualTo(userId("assignee2"));
    }
}
