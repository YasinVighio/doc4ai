package org.codekraken.doc4ai.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.codekraken.doc4ai.Phase3TestSupport;
import org.codekraken.doc4ai.changerequest.domain.RecipientType;
import org.codekraken.doc4ai.changerequest.dto.ChangeRequestDto;
import org.codekraken.doc4ai.changerequest.dto.SubmitChangeRequest;
import org.codekraken.doc4ai.docgroup.dto.DocGroupDto;
import org.codekraken.doc4ai.document.RejectedDocumentCleanupJob;
import org.codekraken.doc4ai.document.domain.RejectionDisposition;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.doctype.dto.DocumentTypeDto;
import org.codekraken.doc4ai.notification.dto.NotificationDto;
import org.codekraken.doc4ai.notification.exception.NotificationNotFoundException;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.settings.SettingsService;
import org.codekraken.doc4ai.settings.dto.AppSettingsDto;
import org.codekraken.doc4ai.workspace.domain.PublishingMode;
import org.codekraken.doc4ai.workspace.dto.WorkspaceDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import jakarta.persistence.EntityManager;

class NotificationServiceTests extends Phase3TestSupport {

    private static final String PENDING = "DOCUMENT_PENDING_REVIEW";
    private static final String APPROVED = "DOCUMENT_APPROVED";
    private static final String REJECTED = "DOCUMENT_REJECTED";
    private static final String CR_SUBMITTED = "CHANGE_REQUEST_SUBMITTED";
    private static final String CR_REASSIGNED = "CHANGE_REQUEST_REASSIGNED";
    private static final String CLEANED_UP = "REJECTED_DOCUMENT_CLEANED_UP";

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private RejectedDocumentCleanupJob cleanupJob;

    @Autowired
    private SettingsService settingsService;

    @Autowired
    private EntityManager entityManager;

    private DocumentTypeDto type;
    private WorkspaceDto approvalWs;
    private WorkspaceDto directWs;
    private DocGroupDto group;

    @BeforeEach
    void setUp() {
        type = docType();
        approvalWs = workspace(PublishingMode.APPROVAL);
        directWs = workspace(PublishingMode.DIRECT);
        group = docGroup(directWs.id(), "Team", null);
        allow("author", Scope.workspace(approvalWs.id()), "DOCUMENT", "CREATE", "UPDATE", "VIEW");
        allow("approver", Scope.workspace(approvalWs.id()), "DOCUMENT", "APPROVE", "REJECT", "VIEW");
        allow("bystander", Scope.workspace(approvalWs.id()), "DOCUMENT", "VIEW");
        allow("submitter", Scope.workspace(directWs.id()), "DOCUMENT", "VIEW", "SUBMIT_CHANGE_REQUEST");
        allow("assignee", Scope.workspace(directWs.id()), "DOCUMENT", "VIEW", "UPDATE");
        allow("assignee2", Scope.workspace(directWs.id()), "DOCUMENT", "VIEW", "UPDATE");
        allow("assigner", Scope.workspace(directWs.id()), "DOCUMENT", "VIEW", "ASSIGN_CHANGE_REQUEST");
    }

    private DocumentDto pendingDoc() {
        return createDoc("author", type.id(), inWorkspace(approvalWs.id()), "Pending doc");
    }

    private List<String> typesOf(String user) {
        return notificationService.list(user).stream().map(NotificationDto::type).toList();
    }

    private ChangeRequestDto submitToAssignee(DocumentDto doc) {
        return changeRequestService.submit("submitter", doc.id(),
                new SubmitChangeRequest("Please fix", RecipientType.USER, userId("assignee")));
    }

    @Test
    @DisplayName("P4-7: a document pending review notifies the approvers and not other viewers")
    void shouldNotifyApprovers_whenDocumentIsPendingReview() {
        DocumentDto doc = pendingDoc();

        assertThat(notificationService.list("approver")).singleElement().satisfies(n -> {
            assertThat(n.type()).isEqualTo(PENDING);
            assertThat(n.documentId()).isEqualTo(doc.id());
            assertThat(n.read()).isFalse();
        });
        assertThat(typesOf("bystander")).isEmpty();
        assertThat(typesOf("author")).isEmpty();
    }

    @Test
    @DisplayName("P4-7: approval notifies the author")
    void shouldNotifyAuthor_whenDocumentApproved() {
        DocumentDto doc = pendingDoc();

        documentService.approveDocument("approver", doc.id());

        assertThat(notificationService.list("author")).singleElement().satisfies(n -> {
            assertThat(n.type()).isEqualTo(APPROVED);
            assertThat(n.documentId()).isEqualTo(doc.id());
        });
    }

    @Test
    @DisplayName("P4-7: rejection notifies the author")
    void shouldNotifyAuthor_whenDocumentRejected() {
        DocumentDto doc = pendingDoc();

        documentService.rejectDocument("approver", doc.id());

        assertThat(notificationService.list("author")).singleElement().satisfies(n -> {
            assertThat(n.type()).isEqualTo(REJECTED);
            assertThat(n.documentId()).isEqualTo(doc.id());
        });
    }

    @Test
    @DisplayName("P4-7: a change request submitted to a user notifies that user only")
    void shouldNotifyAssignee_whenChangeRequestSubmittedToUser() {
        DocumentDto doc = createDoc(SU, type.id(), inWorkspace(directWs.id()), "Published");

        submitToAssignee(doc);

        assertThat(notificationService.list("assignee")).singleElement().satisfies(n -> {
            assertThat(n.type()).isEqualTo(CR_SUBMITTED);
            assertThat(n.documentId()).isEqualTo(doc.id());
        });
        assertThat(typesOf("assignee2")).isEmpty();
        assertThat(typesOf("submitter")).isEmpty();
    }

    @Test
    @DisplayName("P4-7: a change request submitted to a doc group notifies users who may update it")
    void shouldNotifyEditors_whenChangeRequestSubmittedToDocGroup() {
        allow("groupEditor", Scope.docGroup(group.id()), "DOCUMENT", "VIEW", "UPDATE");
        allow("groupReader", Scope.docGroup(group.id()), "DOCUMENT", "VIEW");
        allow("submitter", Scope.docGroup(group.id()), "DOCUMENT", "VIEW", "SUBMIT_CHANGE_REQUEST");
        DocumentDto doc = createDoc(SU, type.id(), inDocGroup(group.id()), "Group doc");

        changeRequestService.submit("submitter", doc.id(),
                new SubmitChangeRequest("Review please", RecipientType.DOC_GROUP, null));

        assertThat(typesOf("groupEditor")).contains(CR_SUBMITTED);
        assertThat(typesOf("groupReader")).isEmpty();
    }

    @Test
    @DisplayName("P4-7: reassigning a change request notifies the new assignee")
    void shouldNotifyNewAssignee_whenChangeRequestReassigned() {
        DocumentDto doc = createDoc(SU, type.id(), inWorkspace(directWs.id()), "Published");
        ChangeRequestDto cr = submitToAssignee(doc);

        changeRequestService.reassign("assigner", cr.id(), userId("assignee2"));

        assertThat(notificationService.list("assignee2")).singleElement().satisfies(n -> {
            assertThat(n.type()).isEqualTo(CR_REASSIGNED);
            assertThat(n.documentId()).isEqualTo(doc.id());
        });
    }

    @Test
    @DisplayName("P4-7: cleaning up a rejected document notifies its author")
    void shouldNotifyAuthor_whenRejectedDocumentCleanedUp() {
        settingsService.updateSettings(SU, new AppSettingsDto("yyyy-MM-dd HH:mm", 30, true, "INFO"));
        DocumentDto doc = pendingDoc();
        documentService.rejectDocument("approver", doc.id());
        documentService.chooseRejectedDisposition("author", doc.id(), RejectionDisposition.DELETE_AFTER_RETENTION);
        entityManager.flush();
        jdbc.update("update document set rejected_at = ? where id = ?",
                OffsetDateTime.ofInstant(NOW.minus(Duration.ofDays(60)), ZoneOffset.UTC), doc.id());
        entityManager.clear();

        int deleted = cleanupJob.runCleanup();

        assertThat(deleted).isEqualTo(1);
        assertThat(typesOf("author")).contains(CLEANED_UP);
    }

    @Test
    @DisplayName("P4-8: unread count reflects own unread notifications and drops after marking read")
    void shouldCountUnreadAndMarkRead_whenUserReadsNotification() {
        pendingDoc();
        pendingDoc();
        long firstId = notificationService.list("approver").getFirst().id();

        assertThat(notificationService.unreadCount("approver")).isEqualTo(2);

        notificationService.markRead("approver", firstId);

        assertThat(notificationService.unreadCount("approver")).isEqualTo(1);
        assertThat(notificationService.list("approver")).filteredOn(n -> n.id() == firstId)
                .singleElement().satisfies(n -> assertThat(n.read()).isTrue());
    }

    @Test
    @DisplayName("P4-8: a user does not see another user's notifications")
    void shouldListOnlyOwnNotifications_whenOthersHaveNotifications() {
        pendingDoc();

        assertThat(notificationService.list("bystander")).isEmpty();
        assertThat(notificationService.unreadCount("bystander")).isZero();
    }

    @Test
    @DisplayName("P4-8: marking another user's notification read is refused and leaves it unread")
    void shouldRefuseMarkRead_whenNotificationBelongsToSomeoneElse() {
        pendingDoc();
        long foreignId = notificationService.list("approver").getFirst().id();

        assertThatThrownBy(() -> notificationService.markRead("bystander", foreignId))
                .isInstanceOf(NotificationNotFoundException.class);

        assertThat(notificationService.unreadCount("approver")).isEqualTo(1);
    }
}
