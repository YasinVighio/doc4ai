package org.codekraken.doc4ai.document;

import org.codekraken.doc4ai.document.domain.DestinationType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

/** Answers whether other structures are still referenced by documents. */
@Service
@RequiredArgsConstructor
public class DocumentUsageService {

    private final DocumentRepository repository;

    @Transactional(readOnly = true)
    public boolean isTypeInUse(long documentTypeId) {
        return repository.existsByDocumentTypeIdOrStagedDocumentTypeId(documentTypeId, documentTypeId);
    }

    @Transactional(readOnly = true)
    public boolean hasDocumentsInDocGroup(long docGroupId) {
        return repository.existsByDestinationTypeAndDestinationId(DestinationType.DOC_GROUP, docGroupId);
    }
}
