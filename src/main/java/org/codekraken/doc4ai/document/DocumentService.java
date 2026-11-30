package org.codekraken.doc4ai.document;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.codekraken.doc4ai.audit.AuditService;
import org.codekraken.doc4ai.document.DocumentSupport.Actor;
import org.codekraken.doc4ai.document.DocumentSupport.Destination;
import org.codekraken.doc4ai.document.domain.DestinationType;
import org.codekraken.doc4ai.document.domain.Document;
import org.codekraken.doc4ai.document.domain.DocumentReview;
import org.codekraken.doc4ai.document.domain.DocumentStatus;
import org.codekraken.doc4ai.document.domain.RejectionDisposition;
import org.codekraken.doc4ai.document.domain.ReviewDecision;
import org.codekraken.doc4ai.document.dto.CreateDocumentRequest;
import org.codekraken.doc4ai.document.dto.DestinationRef;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.document.dto.DocumentRights;
import org.codekraken.doc4ai.document.dto.ReviewDto;
import org.codekraken.doc4ai.document.dto.UpdateDocumentRequest;
import org.codekraken.doc4ai.document.dto.VersionDto;
import org.codekraken.doc4ai.document.exception.DocumentNotFoundException;
import org.codekraken.doc4ai.document.exception.InvalidDocumentStateException;
import org.codekraken.doc4ai.document.util.DocumentMapper;
import org.codekraken.doc4ai.document.util.TagUtil;
import org.codekraken.doc4ai.doctype.DocumentTypeService;
import org.codekraken.doc4ai.notification.domain.NotificationType;
import org.codekraken.doc4ai.privategroup.PrivateGroupService;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.workspace.domain.PublishingMode;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class DocumentService {

    private static final String TARGET_TYPE = "DOCUMENT";

    private final DocumentRepository documents;
    private final DocumentVersionRepository versions;
    private final DocumentReviewRepository reviews;
    private final DocumentSupport support;
    private final DocumentTypeService documentTypeService;
    private final PrivateGroupService privateGroupService;
    private final AuditService auditService;

    @Transactional
    public DocumentDto createDocument(String actor, CreateDocumentRequest request) {
        Actor user = support.actor(actor);
        requireTitle(request.title());
        documentTypeService.nameOf(request.documentTypeId());
        DestinationRef destination = request.destination();
        if (destination == null || destination.type() == null) {
            throw new IllegalArgumentException("Destination is required");
        }
        Document document = new Document(request.title().strip(), request.documentTypeId(), request.content(),
                TagUtil.normalise(request.tags()), user.id(), user.username(), support.now());
        switch (destination.type()) {
            case PRIVATE -> keepPrivate(document, DestinationType.PRIVATE, null);
            case PRIVATE_GROUP -> {
                privateGroupService.requireOwned(actor, DocumentSupport.requireId(destination));
                keepPrivate(document, DestinationType.PRIVATE_GROUP, destination.id());
            }
            default -> {
                support.requireAllowed(user, "CREATE", support.resolve(destination).scope());
                document.setStatus(DocumentStatus.PENDING_REVIEW);
                document.moveTo(destination.type(), destination.id());
            }
        }
        documents.save(document);
        if (document.getStatus() != DocumentStatus.PRIVATE) {
            support.placeInOrganisation(user, document, destination);
        }
        auditService.record(actor, "DOCUMENT_CREATED", TARGET_TYPE, String.valueOf(document.getId()), null);
        return support.toDto(document);
    }

    @Transactional(readOnly = true)
    public DocumentDto getDocument(String actor, long id) {
        return support.toDto(support.requireVisible(support.actor(actor), id));
    }

    /** Like {@link #getDocument} but empty instead of failing when the document is not visible. */
    @Transactional(readOnly = true)
    public Optional<DocumentDto> findDocument(String actor, long id) {
        Actor user = support.actor(actor);
        return documents.findById(id).filter(document -> support.canView(user, document)).map(support::toDto);
    }

    /** Mirrors the permission checks of the document actions, without their state checks. */
    @Transactional(readOnly = true)
    public DocumentRights rightsOf(String actor, long id) {
        Actor user = support.actor(actor);
        Document document = support.requireVisible(user, id);
        if (DocumentStatus.PRIVATE == document.getStatus()) {
            return DocumentRights.forPrivateOwner();
        }

        Scope scope = support.scopeOf(document);
        boolean canUpdate = support.isAllowed(user, "UPDATE", scope);
        boolean canEdit = DocumentStatus.REJECTED != document.getStatus()
                && (canUpdate || support.isOwnPendingOrRejected(user, document));

        return new DocumentRights(canEdit, canUpdate,
                support.isAllowed(user, "APPROVE", scope),
                support.isAllowed(user, "REJECT", scope),
                support.isAllowed(user, "ADD_SUGGESTION", scope),
                support.isAllowed(user, "SUBMIT_CHANGE_REQUEST", scope),
                support.isAllowed(user, "ASSIGN_CHANGE_REQUEST", scope),
                canUpdate);
    }

    @Transactional(readOnly = true)
    public List<DocumentDto> listDocuments(String actor, DestinationRef destination) {
        Actor user = support.actor(actor);
        if (destination == null || destination.type() == null) {
            throw new IllegalArgumentException("Destination is required");
        }
        List<Document> found = switch (destination.type()) {
            case PRIVATE -> documents.findByDestinationTypeAndAuthorIdOrderByIdAsc(DestinationType.PRIVATE,
                    user.id());
            case PRIVATE_GROUP -> {
                privateGroupService.requireOwned(actor, DocumentSupport.requireId(destination));
                yield documents.findByDestinationTypeAndDestinationIdOrderByIdAsc(DestinationType.PRIVATE_GROUP,
                        destination.id());
            }
            default -> documents.findByDestinationTypeAndDestinationIdOrderByIdAsc(destination.type(),
                    DocumentSupport.requireId(destination));
        };
        return found.stream().filter(support.viewFilter(user)).map(support::toDto).toList();
    }

    @Transactional(readOnly = true)
    public List<DocumentDto> listAccessibleDocuments(String actor) {
        Actor user = support.actor(actor);
        return documents.findCandidatesVisibleTo(user.id()).stream().filter(support.viewFilter(user)).map(support::toDto)
                .toList();
    }

    @Transactional
    public DocumentDto updateDocument(String actor, long id, UpdateDocumentRequest request) {
        Actor user = support.actor(actor);
        Document document = support.requireVisible(user, id);
        requireTitle(request.title());
        documentTypeService.nameOf(request.documentTypeId());
        if (document.getStatus() == DocumentStatus.PRIVATE) {
            applyChange(document, request.title().strip(), request.documentTypeId(), request.content(),
                    TagUtil.normalise(request.tags()));
        } else {
            updateOrganisationDocument(user, document, request);
        }
        auditService.record(actor, "DOCUMENT_UPDATED", TARGET_TYPE, String.valueOf(id), null);
        return support.toDto(document);
    }

    @Transactional
    public void deleteDocument(String actor, long id) {
        Actor user = support.actor(actor);
        Document document = support.requireVisible(user, id);
        if (document.getStatus() != DocumentStatus.PRIVATE) {
            support.requireAllowed(user, "DELETE", support.scopeOf(document));
        }
        documents.delete(document);
        documents.flush();
        auditService.record(actor, "DOCUMENT_DELETED", TARGET_TYPE, String.valueOf(id), null);
    }

    @Transactional
    public DocumentDto approveDocument(String actor, long id) {
        Actor user = support.actor(actor);
        Document document = requireReviewable(user, id, "APPROVE");
        if (document.getStatus() == DocumentStatus.PENDING_REVIEW) {
            document.setStatus(DocumentStatus.PUBLISHED);
            support.addVersion(document, document.getAuthorUsername());
        } else if (document.getStatus() == DocumentStatus.PUBLISHED && document.hasStagedUpdate()) {
            String stagedBy = document.getStagedBy();
            applyChange(document, document.getStagedTitle(), document.getStagedDocumentTypeId(),
                    document.getStagedContent(), TagUtil.split(document.getStagedTags()));
            document.clearStagedUpdate();
            support.addVersion(document, stagedBy);
        } else {
            throw new InvalidDocumentStateException("Nothing to approve for document " + id);
        }
        reviews.save(new DocumentReview(id, user.username(), ReviewDecision.APPROVED, support.now()));
        support.notifyAuthor(document, NotificationType.DOCUMENT_APPROVED, "approved");
        auditService.record(actor, "DOCUMENT_APPROVED", TARGET_TYPE, String.valueOf(id), null);
        return support.toDto(document);
    }

    /** Rejects a pending document, or discards a staged update of a published one. */
    @Transactional
    public DocumentDto rejectDocument(String actor, long id) {
        Actor user = support.actor(actor);
        Document document = requireReviewable(user, id, "REJECT");
        if (document.getStatus() == DocumentStatus.PENDING_REVIEW) {
            document.setStatus(DocumentStatus.REJECTED);
            document.setRejectedAt(support.now());
        } else if (document.getStatus() == DocumentStatus.PUBLISHED && document.hasStagedUpdate()) {
            document.clearStagedUpdate();
        } else {
            throw new InvalidDocumentStateException("Nothing to reject for document " + id);
        }
        reviews.save(new DocumentReview(id, user.username(), ReviewDecision.REJECTED, support.now()));
        support.notifyAuthor(document, NotificationType.DOCUMENT_REJECTED, "rejected");
        auditService.record(actor, "DOCUMENT_REJECTED", TARGET_TYPE, String.valueOf(id), null);
        return support.toDto(document);
    }

    @Transactional
    public DocumentDto chooseRejectedDisposition(String actor, long id, RejectionDisposition disposition) {
        Actor user = support.actor(actor);
        Document document = support.requireVisible(user, id);
        if (!support.isAuthor(user, document)) {
            throw new AccessDeniedException("Only the author may decide what happens to a rejected document");
        }
        if (document.getStatus() != DocumentStatus.REJECTED || document.getRejectionDisposition() != null) {
            throw new InvalidDocumentStateException("Document " + id + " has no open rejection decision");
        }
        document.setRejectionDisposition(disposition);
        if (disposition == RejectionDisposition.KEEP_PRIVATE) {
            keepPrivate(document, DestinationType.PRIVATE, null);
            document.setRejectedAt(null);
        }
        document.setUpdatedAt(support.now());
        return support.toDto(document);
    }

    @Transactional
    public DocumentDto moveDocument(String actor, long id, DestinationRef destination) {
        Actor user = support.actor(actor);
        Document document = support.requireVisible(user, id);
        if (destination == null || destination.type() == null) {
            throw new IllegalArgumentException("Destination is required");
        }
        String from = describe(document.getDestinationType(), document.getDestinationId());
        if (document.getStatus() == DocumentStatus.PRIVATE) {
            movePrivate(actor, document, destination);
        } else {
            Destination target = support.resolve(destination);
            support.requireAllowed(user, "UPDATE", support.scopeOf(document));
            support.requireAllowed(user, "CREATE", target.scope());
            document.moveTo(destination.type(), destination.id());
        }
        document.setUpdatedAt(support.now());
        auditService.record(actor, "DOCUMENT_MOVED", TARGET_TYPE, String.valueOf(id),
                from + " -> " + describe(destination.type(), destination.id()));
        return support.toDto(document);
    }

    @Transactional(readOnly = true)
    public List<VersionDto> listVersions(String actor, long id) {
        support.requireVisible(support.actor(actor), id);
        return versions.findByDocumentIdOrderByVersionNumberAsc(id).stream().map(DocumentMapper::toDto).toList();
    }

    @Transactional(readOnly = true)
    public VersionDto getVersion(String actor, long id, int number) {
        support.requireVisible(support.actor(actor), id);
        return versions.findByDocumentIdAndVersionNumber(id, number).map(DocumentMapper::toDto)
                .orElseThrow(() -> new DocumentNotFoundException("Version " + number + " of document " + id
                        + " not found"));
    }

    @Transactional(readOnly = true)
    public List<ReviewDto> listReviews(String actor, long id) {
        support.requireVisible(support.actor(actor), id);
        return reviews.findByDocumentIdOrderByIdAsc(id).stream().map(DocumentMapper::toDto).toList();
    }

    private void updateOrganisationDocument(Actor user, Document document, UpdateDocumentRequest request) {
        Scope scope = support.scopeOf(document);
        if (!support.isOwnPendingOrRejected(user, document)) {
            support.requireAllowed(user, "UPDATE", scope);
        }
        String title = request.title().strip();
        Set<String> tags = TagUtil.normalise(request.tags());
        switch (document.getStatus()) {
            case REJECTED -> throw new InvalidDocumentStateException("A rejected document cannot be updated");
            case PENDING_REVIEW -> applyChange(document, title, request.documentTypeId(), request.content(), tags);
            case PUBLISHED -> {
                boolean direct = support.resolve(document).mode() == PublishingMode.DIRECT
                        || support.isAllowed(user, "APPROVE", scope);
                if (direct) {
                    applyChange(document, title, request.documentTypeId(), request.content(), tags);
                    document.clearStagedUpdate();
                    support.addVersion(document, user.username());
                } else {
                    document.setStagedTitle(title);
                    document.setStagedDocumentTypeId(request.documentTypeId());
                    document.setStagedContent(request.content() == null ? "" : request.content());
                    document.setStagedTags(TagUtil.join(tags));
                    document.setStagedBy(user.username());
                    document.setUpdatedAt(support.now());
                    support.notifyApprovers(user, document);
                }
            }
            default -> throw new InvalidDocumentStateException("Document cannot be updated in its current state");
        }
    }

    /** Loads a document the actor may review: needs the permission and an organisation document. */
    private Document requireReviewable(Actor user, long id, String action) {
        Document document = support.requireVisible(user, id);
        if (document.getStatus() == DocumentStatus.PRIVATE) {
            throw new InvalidDocumentStateException("A private document is not reviewed");
        }
        support.requireAllowed(user, action, support.scopeOf(document));
        return document;
    }

    private void movePrivate(String actor, Document document, DestinationRef destination) {
        switch (destination.type()) {
            case PRIVATE -> document.moveTo(DestinationType.PRIVATE, null);
            case PRIVATE_GROUP -> {
                privateGroupService.requireOwned(actor, DocumentSupport.requireId(destination));
                document.moveTo(DestinationType.PRIVATE_GROUP, destination.id());
            }
            default -> throw new IllegalArgumentException("A private document is moved to the organisation by "
                    + "sharing it");
        }
    }

    private void applyChange(Document document, String title, long documentTypeId, String content,
            Set<String> tags) {
        document.setTitle(title);
        document.setDocumentTypeId(documentTypeId);
        document.setContent(content);
        document.getTags().clear();
        document.getTags().addAll(tags);
        document.setUpdatedAt(support.now());
    }

    private static void keepPrivate(Document document, DestinationType type, Long id) {
        document.setStatus(DocumentStatus.PRIVATE);
        document.moveTo(type, id);
    }

    private static void requireTitle(String title) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Document title is required");
        }
    }

    private static String describe(DestinationType type, Long id) {
        return id == null ? type.name() : type + ":" + id;
    }
}
