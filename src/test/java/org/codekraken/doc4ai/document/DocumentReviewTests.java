package org.codekraken.doc4ai.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Set;

import org.codekraken.doc4ai.Phase2TestSupport;
import org.codekraken.doc4ai.document.domain.DestinationType;
import org.codekraken.doc4ai.document.domain.DocumentStatus;
import org.codekraken.doc4ai.document.domain.RejectionDisposition;
import org.codekraken.doc4ai.document.domain.ReviewDecision;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.document.dto.ReviewDto;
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

class DocumentReviewTests extends Phase2TestSupport {

    private DocumentTypeDto type;
    private WorkspaceDto ws;
    private DocumentDto pending;

    @BeforeEach
    void setUp() {
        type = docType();
        ws = workspace(PublishingMode.APPROVAL);
        allow("author", Scope.workspace(ws.id()), "DOCUMENT", "CREATE", "UPDATE", "VIEW");
        allow("approver", Scope.workspace(ws.id()), "DOCUMENT", "APPROVE", "REJECT", "VIEW");
        allow("approver2", Scope.workspace(ws.id()), "DOCUMENT", "APPROVE", "REJECT", "VIEW");
        pending = createDoc("author", type.id(), inWorkspace(ws.id()), "Guide");
    }

    private UpdateDocumentRequest change() {
        return new UpdateDocumentRequest("Guide", type.id(), CHANGED, Set.of());
    }

    @Test
    @DisplayName("P2-20: approving a pending document publishes version 1 and records the approver")
    void shouldPublishVersionOne_whenPendingDocumentApproved() {
        DocumentDto approved = documentService.approveDocument("approver", pending.id());

        assertThat(approved.status()).isEqualTo(DocumentStatus.PUBLISHED);
        assertThat(approved.currentVersion()).isEqualTo(1);
        assertThat(documentService.getVersion("approver", pending.id(), 1).content()).isEqualTo(ORIGINAL);
        assertThat(documentService.listReviews("approver", pending.id()))
                .extracting(ReviewDto::reviewer, ReviewDto::decision)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("approver", ReviewDecision.APPROVED));
    }

    @Test
    @DisplayName("P2-20: approving a staged update creates a new version with the staged content")
    void shouldCreateVersionFromStagedContent_whenStagedUpdateApproved() {
        documentService.approveDocument("approver", pending.id());
        documentService.updateDocument("author", pending.id(), change());

        DocumentDto approved = documentService.approveDocument("approver", pending.id());

        assertThat(approved.currentVersion()).isEqualTo(2);
        assertThat(approved.content()).isEqualTo(CHANGED);
        assertThat(approved.stagedContent()).isNull();
        assertThat(documentService.getVersion("approver", pending.id(), 1).content()).isEqualTo(ORIGINAL);
        assertThat(documentService.listReviews("approver", pending.id())).hasSize(2)
                .allMatch(review -> review.decision() == ReviewDecision.APPROVED);
    }

    @Test
    @DisplayName("P2-21: a single approval suffices, a second approval is refused")
    void shouldRefuseSecondApproval_whenAlreadyApproved() {
        documentService.approveDocument("approver", pending.id());

        assertThatThrownBy(() -> documentService.approveDocument("approver2", pending.id()))
                .isInstanceOf(InvalidDocumentStateException.class);
        assertThat(documentService.listReviews("approver", pending.id())).hasSize(1);
    }

    @Test
    @DisplayName("P2-21: rejecting an already approved document is refused")
    void shouldRefuseRejection_whenAlreadyApproved() {
        documentService.approveDocument("approver", pending.id());

        assertThatThrownBy(() -> documentService.rejectDocument("approver2", pending.id()))
                .isInstanceOf(InvalidDocumentStateException.class);
        assertThat(documentService.getDocument("approver", pending.id()).status())
                .isEqualTo(DocumentStatus.PUBLISHED);
    }

    @Test
    @DisplayName("P2-21: approving an already rejected document is refused")
    void shouldRefuseApproval_whenAlreadyRejected() {
        documentService.rejectDocument("approver", pending.id());

        assertThatThrownBy(() -> documentService.approveDocument("approver2", pending.id()))
                .isInstanceOf(InvalidDocumentStateException.class);
        assertThat(documentService.getDocument("approver", pending.id()).status())
                .isEqualTo(DocumentStatus.REJECTED);
    }

    @Test
    @DisplayName("P2-22: rejecting a pending document marks it REJECTED and records the reviewer")
    void shouldMarkRejected_whenPendingDocumentRejected() {
        DocumentDto rejected = documentService.rejectDocument("approver", pending.id());

        assertThat(rejected.status()).isEqualTo(DocumentStatus.REJECTED);
        assertThat(rejected.currentVersion()).isZero();
        assertThat(documentService.listReviews("approver", pending.id()))
                .extracting(ReviewDto::reviewer, ReviewDto::decision)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("approver", ReviewDecision.REJECTED));
    }

    @Test
    @DisplayName("P2-23: a published document cannot be rejected")
    void shouldRefuseRejection_whenDocumentIsPublishedWithoutStagedUpdate() {
        documentService.approveDocument("approver", pending.id());

        assertThatThrownBy(() -> documentService.rejectDocument("approver", pending.id()))
                .isInstanceOf(InvalidDocumentStateException.class);
    }

    @Test
    @DisplayName("P2-23: rejecting a staged update discards only the update")
    void shouldDiscardStagedUpdate_whenStagedUpdateRejected() {
        documentService.approveDocument("approver", pending.id());
        documentService.updateDocument("author", pending.id(), change());

        DocumentDto result = documentService.rejectDocument("approver", pending.id());

        assertThat(result.status()).isEqualTo(DocumentStatus.PUBLISHED);
        assertThat(result.stagedContent()).isNull();
        assertThat(result.content()).isEqualTo(ORIGINAL);
        assertThat(result.currentVersion()).isEqualTo(1);
    }

    @Test
    @DisplayName("P2-25: author keeps a rejected document as private document")
    void shouldBecomePrivateDocument_whenAuthorKeepsRejectedPrivate() {
        documentService.rejectDocument("approver", pending.id());

        DocumentDto kept = documentService.chooseRejectedDisposition("author", pending.id(),
                RejectionDisposition.KEEP_PRIVATE);

        assertThat(kept.status()).isEqualTo(DocumentStatus.PRIVATE);
        assertThat(kept.destination().type()).isEqualTo(DestinationType.PRIVATE);
        assertThat(documentService.listAccessibleDocuments("author")).extracting(DocumentDto::id)
                .contains(pending.id());
    }

    @Test
    @DisplayName("P2-25: author chooses delete-after-retention, document stays REJECTED with timestamp")
    void shouldStayRejectedAndFlagged_whenAuthorChoosesDeleteAfterRetention() {
        documentService.rejectDocument("approver", pending.id());

        DocumentDto flagged = documentService.chooseRejectedDisposition("author", pending.id(),
                RejectionDisposition.DELETE_AFTER_RETENTION);

        assertThat(flagged.status()).isEqualTo(DocumentStatus.REJECTED);
        assertThat(flagged.rejectionDisposition()).isEqualTo(RejectionDisposition.DELETE_AFTER_RETENTION);
        assertThat(flagged.rejectedAt()).isNotNull();
    }

    @Test
    @DisplayName("P2-25: only the author may choose the disposition")
    void shouldRefuseDisposition_whenActorIsNotAuthor() {
        documentService.rejectDocument("approver", pending.id());

        assertThatThrownBy(() -> documentService.chooseRejectedDisposition("approver", pending.id(),
                RejectionDisposition.KEEP_PRIVATE))
                .isInstanceOfAny(AccessDeniedException.class,
                        org.codekraken.doc4ai.document.exception.DocumentNotFoundException.class);
        assertThat(documentService.getDocument("approver", pending.id()).status())
                .isEqualTo(DocumentStatus.REJECTED);
    }

    @Test
    @DisplayName("P2-26: approving without DOCUMENT:APPROVE is denied")
    void shouldDenyApproval_whenUserLacksApprovePermission() {
        allow("viewer", Scope.workspace(ws.id()), "DOCUMENT", "VIEW", "REJECT");

        assertThatThrownBy(() -> documentService.approveDocument("viewer", pending.id()))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(documentService.getDocument("author", pending.id()).status())
                .isEqualTo(DocumentStatus.PENDING_REVIEW);
    }

    @Test
    @DisplayName("P2-26: rejecting without DOCUMENT:REJECT is denied")
    void shouldDenyRejection_whenUserLacksRejectPermission() {
        allow("viewer", Scope.workspace(ws.id()), "DOCUMENT", "VIEW", "APPROVE");

        assertThatThrownBy(() -> documentService.rejectDocument("viewer", pending.id()))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(documentService.getDocument("author", pending.id()).status())
                .isEqualTo(DocumentStatus.PENDING_REVIEW);
    }
}
