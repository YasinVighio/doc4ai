package org.codekraken.doc4ai.changerequest;

import java.time.Clock;
import java.util.List;

import org.codekraken.doc4ai.audit.AuditService;
import org.codekraken.doc4ai.changerequest.domain.ChangeRequest;
import org.codekraken.doc4ai.changerequest.domain.ChangeRequestStatus;
import org.codekraken.doc4ai.changerequest.domain.RecipientType;
import org.codekraken.doc4ai.changerequest.dto.ChangeRequestDto;
import org.codekraken.doc4ai.changerequest.dto.SubmitChangeRequest;
import org.codekraken.doc4ai.changerequest.exception.ChangeRequestNotFoundException;
import org.codekraken.doc4ai.changerequest.exception.InvalidChangeRequestStateException;
import org.codekraken.doc4ai.changerequest.exception.InvalidRecipientException;
import org.codekraken.doc4ai.changerequest.util.ChangeRequestMapper;
import org.codekraken.doc4ai.document.DocumentService;
import org.codekraken.doc4ai.document.domain.DocumentStatus;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.document.exception.DocumentNotFoundException;
import org.codekraken.doc4ai.document.util.DocumentScopes;
import org.codekraken.doc4ai.document.exception.InvalidDocumentStateException;
import org.codekraken.doc4ai.notification.NotificationService;
import org.codekraken.doc4ai.notification.domain.NotificationType;
import org.codekraken.doc4ai.security.PermissionService;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.user.UserAccountService;
import org.codekraken.doc4ai.user.dto.UserAccount;
import org.codekraken.doc4ai.user.exception.UserNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ChangeRequestService {

    private static final String ENTITY = "DOCUMENT";
    private static final String TARGET_TYPE = "CHANGE_REQUEST";

    private final ChangeRequestRepository repository;
    private final DocumentService documentService;
    private final PermissionService permissionService;
    private final UserAccountService userAccounts;
    private final AuditService auditService;
    private final NotificationService notifications;

    @Transactional
    public ChangeRequestDto submit(String actor, long documentId, SubmitChangeRequest request) {
        DocumentDto document = documentService.getDocument(actor, documentId);
        if (document.status() != DocumentStatus.PUBLISHED) {
            throw new InvalidDocumentStateException("Change requests exist only for published documents");
        }
        Scope scope = scopeOf(document);
        permissionService.requireAllowed(actor, ENTITY, "SUBMIT_CHANGE_REQUEST", scope);
        if (request.recipientType() == null) {
            throw new IllegalArgumentException("Recipient type is required");
        }
        Long assignee = null;
        if (request.recipientType() == RecipientType.USER) {
            if (request.targetUserId() == null) {
                throw new IllegalArgumentException("A user recipient needs a target user");
            }
            assignee = requireUpdater(request.targetUserId(), scope).id();
        }
        ChangeRequest saved = repository.save(new ChangeRequest(documentId, request.message(),
                request.recipientType(), assignee, actor, Clock.systemUTC().instant()));
        auditService.record(actor, "CHANGE_REQUEST_SUBMITTED", TARGET_TYPE, String.valueOf(saved.getId()), null);
        String text = "A change was requested for document \"" + document.title() + "\"";
        if (assignee != null) {
            notifications.notifyUser(assignee, NotificationType.CHANGE_REQUEST_SUBMITTED, documentId, text);
        } else {
            notifications.notifyUsersAllowed("UPDATE", scope, userAccounts.findByUsername(actor)
                    .map(UserAccount::id).orElse(null), NotificationType.CHANGE_REQUEST_SUBMITTED, documentId, text);
        }
        return ChangeRequestMapper.toDto(saved);
    }

    @Transactional
    public ChangeRequestDto reassign(String actor, long changeRequestId, long newAssigneeUserId) {
        ChangeRequest request = load(changeRequestId);
        DocumentDto document = documentService.getDocument(actor, request.getDocumentId());
        Scope scope = scopeOf(document);
        permissionService.requireAllowed(actor, ENTITY, "ASSIGN_CHANGE_REQUEST", scope);
        requireOpen(request);
        UserAccount assignee = requireUpdater(newAssigneeUserId, scope);
        request.setAssigneeUserId(assignee.id());
        request.setStatus(ChangeRequestStatus.CHANGE_REQUESTED);
        auditService.record(actor, "CHANGE_REQUEST_ASSIGNED", TARGET_TYPE, String.valueOf(changeRequestId), null);
        notifications.notifyUser(assignee.id(), NotificationType.CHANGE_REQUEST_REASSIGNED, document.id(),
                "A change request for document \"" + document.title() + "\" was assigned to you");
        return ChangeRequestMapper.toDto(request);
    }

    /** Marks the request done; the assignee has changed the document through the normal update workflow. */
    @Transactional
    public ChangeRequestDto complete(String actor, long changeRequestId) {
        ChangeRequest request = load(changeRequestId);
        Scope scope = scopeOf(documentService.getDocument(actor, request.getDocumentId()));
        permissionService.requireAllowed(actor, ENTITY, "UPDATE", scope);
        requireOpen(request);
        request.setStatus(ChangeRequestStatus.COMPLETED);
        auditService.record(actor, "CHANGE_REQUEST_COMPLETED", TARGET_TYPE, String.valueOf(changeRequestId), null);
        return ChangeRequestMapper.toDto(request);
    }

    @Transactional(readOnly = true)
    public List<ChangeRequestDto> list(String actor, long documentId) {
        documentService.getDocument(actor, documentId);
        return repository.findByDocumentIdOrderByIdAsc(documentId).stream().map(ChangeRequestMapper::toDto)
                .toList();
    }

    /** Open requests without assignee that the actor could pick up: they may update the document. */
    @Transactional(readOnly = true)
    public List<ChangeRequestDto> listUnassigned(String actor) {
        return repository.findByAssigneeUserIdIsNullAndStatusNotOrderByIdAsc(ChangeRequestStatus.COMPLETED).stream()
                .filter(request -> documentService.findDocument(actor, request.getDocumentId())
                        .filter(document -> permissionService.isAllowed(actor, ENTITY, "UPDATE", scopeOf(document)))
                        .isPresent())
                .map(ChangeRequestMapper::toDto)
                .toList();
    }

    /** Called when a user is deleted: their open requests go back to the pool. */
    @Transactional
    public void unassignUser(long userId) {
        for (ChangeRequest request : repository.findByAssigneeUserId(userId)) {
            request.setAssigneeUserId(null);
            if (request.getStatus() == ChangeRequestStatus.CHANGE_REQUESTED) {
                request.setStatus(ChangeRequestStatus.UNASSIGNED_CHANGE_REQUESTED);
            }
        }
        repository.flush();
    }

    private UserAccount requireUpdater(long userId, Scope scope) {
        UserAccount account = userAccounts.findById(userId).orElseThrow(() -> new UserNotFoundException(userId));
        if (!permissionService.isAllowed(account.username(), ENTITY, "UPDATE", scope)) {
            throw new InvalidRecipientException("User " + account.username() + " may not update this document");
        }
        return account;
    }

    private ChangeRequest load(long id) {
        return repository.findById(id).orElseThrow(() -> new ChangeRequestNotFoundException(id));
    }

    private static void requireOpen(ChangeRequest request) {
        if (request.getStatus() == ChangeRequestStatus.COMPLETED) {
            throw new InvalidChangeRequestStateException(request.getId());
        }
    }

    private static Scope scopeOf(DocumentDto document) {
        Scope scope = DocumentScopes.of(document.destination().type(), document.destination().id());
        if (scope == null) {
            throw new DocumentNotFoundException(document.id());
        }
        return scope;
    }
}
