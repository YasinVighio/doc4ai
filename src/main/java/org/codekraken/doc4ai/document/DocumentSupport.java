package org.codekraken.doc4ai.document;

import java.time.Clock;
import java.time.Instant;
import java.util.function.Predicate;
import java.util.HashMap;
import java.util.Map;

import org.codekraken.doc4ai.docgroup.DocGroupService;
import org.codekraken.doc4ai.document.domain.DestinationType;
import org.codekraken.doc4ai.document.domain.Document;
import org.codekraken.doc4ai.document.domain.DocumentStatus;
import org.codekraken.doc4ai.document.domain.DocumentVersion;
import org.codekraken.doc4ai.document.dto.DestinationRef;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.document.exception.DocumentNotFoundException;
import org.codekraken.doc4ai.document.util.DocumentMapper;
import org.codekraken.doc4ai.document.util.DocumentScopes;
import org.codekraken.doc4ai.document.util.TagUtil;
import org.codekraken.doc4ai.doctype.DocumentTypeService;
import org.codekraken.doc4ai.notification.NotificationService;
import org.codekraken.doc4ai.notification.domain.NotificationType;
import org.codekraken.doc4ai.security.PermissionService;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.user.UserAccountService;
import org.codekraken.doc4ai.user.dto.UserAccount;
import org.codekraken.doc4ai.workspace.WorkspaceService;
import org.codekraken.doc4ai.workspace.domain.PublishingMode;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

/** Rules shared by the document services: who sees what, where a document lives, how it gets published. */
@Component
@RequiredArgsConstructor
class DocumentSupport {

    static final String ENTITY = "DOCUMENT";

    /** The acting user, resolved once per operation. */
    record Actor(long id, String username) {
    }

    /** Permission scope and publishing mode of an organisation destination. */
    record Destination(Scope scope, PublishingMode mode) {
    }

    private final DocumentRepository documents;
    private final DocumentVersionRepository versions;
    private final WorkspaceService workspaceService;
    private final DocGroupService docGroupService;
    private final DocumentTypeService documentTypeService;
    private final PermissionService permissionService;
    private final UserAccountService userAccounts;
    private final NotificationService notifications;
    private final Clock clock;

    Actor actor(String username) {
        UserAccount account = userAccounts.findByUsername(username).filter(UserAccount::active)
                .orElseThrow(() -> new AccessDeniedException("Unknown or inactive user"));
        return new Actor(account.id(), account.username());
    }

    Instant now() {
        return clock.instant();
    }

    /** Loads the document if the actor may see it; otherwise it looks like it does not exist. */
    Document requireVisible(Actor actor, long id) {
        return documents.findById(id).filter(document -> canView(actor, document))
                .orElseThrow(() -> new DocumentNotFoundException(id));
    }

    boolean canView(Actor actor, Document document) {
        if (document.getStatus() == DocumentStatus.PRIVATE) {
            return isAuthor(actor, document);
        }
        return isOwnPendingOrRejected(actor, document)
                || permissionService.isAllowed(actor.username(), ENTITY, "VIEW", scopeOf(document));
    }

    /** Filter for lists; remembers the view decision per scope. */
    Predicate<Document> viewFilter(Actor actor) {
        Map<Scope, Boolean> viewByScope = new HashMap<>();
        return document -> {
            if (document.getStatus() == DocumentStatus.PRIVATE) {
                return isAuthor(actor, document);
            }
            return isOwnPendingOrRejected(actor, document) || viewByScope.computeIfAbsent(scopeOf(document),
                    scope -> permissionService.isAllowed(actor.username(), ENTITY, "VIEW", scope));
        };
    }

    boolean isAuthor(Actor actor, Document document) {
        return document.getAuthorId() != null && document.getAuthorId() == actor.id();
    }

    /** The author may always see and edit own document while it waits for review or after rejection. */
    boolean isOwnPendingOrRejected(Actor actor, Document document) {
        return isAuthor(actor, document) && (document.getStatus() == DocumentStatus.PENDING_REVIEW
                || document.getStatus() == DocumentStatus.REJECTED);
    }

    boolean isAllowed(Actor actor, String action, Scope scope) {
        return permissionService.isAllowed(actor.username(), ENTITY, action, scope);
    }

    void requireAllowed(Actor actor, String action, Scope scope) {
        permissionService.requireAllowed(actor.username(), ENTITY, action, scope);
    }

    /** Scope of a document that lives in an organisation destination. */
    Scope scopeOf(Document document) {
        Scope scope = DocumentScopes.of(document.getDestinationType(), document.getDestinationId());
        if (scope == null) {
            throw new IllegalStateException("Document " + document.getId() + " is not in an organisation");
        }
        return scope;
    }

    /** Resolves a workspace or doc group destination; fails if it does not exist. */
    Destination resolve(DestinationRef destination) {
        if (destination == null || destination.type() == null) {
            throw new IllegalArgumentException("Destination is required");
        }
        return switch (destination.type()) {
            case WORKSPACE -> new Destination(Scope.workspace(requireId(destination)),
                    workspaceService.publishingModeOf(destination.id()));
            case DOC_GROUP -> new Destination(Scope.docGroup(requireId(destination)),
                    docGroupService.describe(destination.id()).effectivePublishingMode());
            default -> throw new IllegalArgumentException("Not an organisation destination: " + destination.type());
        };
    }

    Destination resolve(Document document) {
        return resolve(new DestinationRef(document.getDestinationType(), document.getDestinationId()));
    }

    static long requireId(DestinationRef destination) {
        if (destination.id() == null) {
            throw new IllegalArgumentException("Destination id is required for " + destination.type());
        }
        return destination.id();
    }

    /**
     * Puts a document into an organisation destination through its workflow: needs DOCUMENT:CREATE there, and
     * is published at once (DIRECT) or waits for review (APPROVAL). Nobody bypasses the review.
     */
    void placeInOrganisation(Actor actor, Document document, DestinationRef destination) {
        Destination target = resolve(destination);
        requireAllowed(actor, "CREATE", target.scope());
        document.moveTo(destination.type(), destination.id());
        document.setRejectionDisposition(null);
        document.setRejectedAt(null);
        if (target.mode() == PublishingMode.DIRECT) {
            document.setStatus(DocumentStatus.PUBLISHED);
            addVersion(document, document.getAuthorUsername());
        } else {
            document.setStatus(DocumentStatus.PENDING_REVIEW);
            notifyApprovers(actor, document);
        }
        document.setUpdatedAt(now());
    }

    /** Tells everyone who may approve in the document's scope (except the actor) that it awaits review. */
    void notifyApprovers(Actor actor, Document document) {
        notifications.notifyUsersAllowed("APPROVE", scopeOf(document), actor.id(),
                NotificationType.DOCUMENT_PENDING_REVIEW, document.getId(),
                "Document \"" + document.getTitle() + "\" is waiting for review");
    }

    void notifyAuthor(Document document, NotificationType type, String outcome) {
        notifications.notifyUser(document.getAuthorId(), type, document.getId(),
                "Document \"" + document.getTitle() + "\" was " + outcome);
    }

    /** Snapshots the document's current state as the next published version. */
    void addVersion(Document document, String createdBy) {
        int number = document.getCurrentVersion() + 1;
        versions.save(new DocumentVersion(document.getId(), number, document.getTitle(), document.getContent(),
                TagUtil.join(document.getTags()), createdBy, now()));
        document.setCurrentVersion(number);
    }

    DocumentDto toDto(Document document) {
        return DocumentMapper.toDto(document, documentTypeService.nameOf(document.getDocumentTypeId()));
    }
}
