package org.codekraken.doc4ai.document;

import java.util.List;

import org.codekraken.doc4ai.audit.AuditService;
import org.codekraken.doc4ai.docgroup.DocGroupService;
import org.codekraken.doc4ai.docgroup.dto.DocGroupDto;
import org.codekraken.doc4ai.docgroup.dto.DocGroupRequest;
import org.codekraken.doc4ai.document.DocumentSupport.Actor;
import org.codekraken.doc4ai.document.domain.DestinationType;
import org.codekraken.doc4ai.document.domain.Document;
import org.codekraken.doc4ai.document.domain.DocumentStatus;
import org.codekraken.doc4ai.document.dto.DestinationRef;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.document.exception.InvalidDocumentStateException;
import org.codekraken.doc4ai.privategroup.PrivateGroupService;
import org.codekraken.doc4ai.privategroup.dto.PrivateGroupDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

/** Moves private documents and private groups into the organisation through the destination's workflow. */
@Service
@RequiredArgsConstructor
public class SharingService {

    private final DocumentRepository documents;
    private final DocumentSupport support;
    private final DocGroupService docGroupService;
    private final PrivateGroupService privateGroupService;
    private final AuditService auditService;

    @Transactional
    public DocumentDto shareDocument(String actor, long documentId, DestinationRef destination) {
        Actor user = support.actor(actor);
        Document document = support.requireVisible(user, documentId);
        if (document.getStatus() != DocumentStatus.PRIVATE) {
            throw new InvalidDocumentStateException("Only private documents can be shared");
        }
        support.placeInOrganisation(user, document, destination);
        auditService.record(actor, "DOCUMENT_SHARED", "DOCUMENT", String.valueOf(documentId), null);
        return support.toDto(document);
    }

    /**
     * Shares all documents of a private group. Into a doc group they join it; into a workspace a doc group of
     * the same name is created first. The private group is removed afterwards.
     */
    @Transactional
    public List<DocumentDto> sharePrivateGroup(String actor, long privateGroupId, DestinationRef destination) {
        Actor user = support.actor(actor);
        PrivateGroupDto group = privateGroupService.getPrivateGroup(actor, privateGroupId);
        support.requireAllowed(user, "CREATE", support.resolve(destination).scope());
        DestinationRef target = destination;
        if (destination.type() == DestinationType.WORKSPACE) {
            DocGroupDto created = docGroupService.createDocGroup(actor, destination.id(),
                    new DocGroupRequest(group.name(), null, null));
            target = new DestinationRef(DestinationType.DOC_GROUP, created.id());
        }
        List<Document> shared = documents.findByDestinationTypeAndDestinationIdOrderByIdAsc(
                DestinationType.PRIVATE_GROUP, privateGroupId);
        for (Document document : shared) {
            support.placeInOrganisation(user, document, target);
            auditService.record(actor, "DOCUMENT_SHARED", "DOCUMENT", String.valueOf(document.getId()), null);
        }
        privateGroupService.deletePrivateGroup(actor, privateGroupId);
        return shared.stream().map(support::toDto).toList();
    }
}
