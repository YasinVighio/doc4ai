package org.codekraken.doc4ai.doctype;

import java.util.List;

import org.codekraken.doc4ai.audit.AuditService;
import org.codekraken.doc4ai.doctype.domain.DocumentType;
import org.codekraken.doc4ai.doctype.dto.DocumentTypeDto;
import org.codekraken.doc4ai.doctype.dto.DocumentTypeRequest;
import org.codekraken.doc4ai.doctype.exception.DocumentTypeInUseException;
import org.codekraken.doc4ai.doctype.exception.DocumentTypeNotFoundException;
import org.codekraken.doc4ai.document.DocumentUsageService;
import org.codekraken.doc4ai.security.PermissionService;
import org.codekraken.doc4ai.security.dto.Scope;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class DocumentTypeService {

    private static final String ENTITY = "DOCUMENT_TYPE";

    private final DocumentTypeRepository repository;
    private final DocumentUsageService documentUsage;
    private final PermissionService permissionService;
    private final AuditService auditService;

    @Transactional
    public DocumentTypeDto createDocumentType(String actor, DocumentTypeRequest request) {
        permissionService.requireAllowed(actor, ENTITY, "CREATE", Scope.global());
        validate(request);
        DocumentType type = repository.save(new DocumentType(request.name().strip(), request.description()));
        auditService.record(actor, "DOCUMENT_TYPE_CREATED", ENTITY, String.valueOf(type.getId()), null);
        return toDto(type);
    }

    @Transactional
    public DocumentTypeDto updateDocumentType(String actor, long id, DocumentTypeRequest request) {
        permissionService.requireAllowed(actor, ENTITY, "UPDATE", Scope.global());
        validate(request);
        DocumentType type = load(id);
        type.setName(request.name().strip());
        type.setDescription(request.description());
        auditService.record(actor, "DOCUMENT_TYPE_UPDATED", ENTITY, String.valueOf(id), null);
        return toDto(type);
    }

    @Transactional(readOnly = true)
    public DocumentTypeDto getDocumentType(String actor, long id) {
        permissionService.requireAllowed(actor, ENTITY, "VIEW", Scope.global());
        return toDto(load(id));
    }

    @Transactional(readOnly = true)
    public List<DocumentTypeDto> listDocumentTypes(String actor) {
        permissionService.requireAllowed(actor, ENTITY, "VIEW", Scope.global());
        return repository.findAll().stream().map(DocumentTypeService::toDto).toList();
    }

    @Transactional(readOnly = true)
    public List<DocumentTypeDto> findDocumentTypes(String actor, String name) {
        String wanted = name == null ? "" : name.strip().toLowerCase(java.util.Locale.ROOT);
        return listDocumentTypes(actor).stream()
                .filter(type -> type.name().toLowerCase(java.util.Locale.ROOT).contains(wanted))
                .toList();
    }

    /** Pick-list for every logged-in user: anyone who creates a document must be able to choose its type. */
    @Transactional(readOnly = true)
    public List<DocumentTypeDto> listAvailableTypes() {
        return repository.findAll().stream().map(DocumentTypeService::toDto).toList();
    }

    @Transactional
    public void deleteDocumentType(String actor, long id) {
        permissionService.requireAllowed(actor, ENTITY, "DELETE", Scope.global());
        DocumentType type = load(id);
        if (documentUsage.isTypeInUse(id)) {
            throw new DocumentTypeInUseException(id);
        }
        repository.delete(type);
        auditService.record(actor, "DOCUMENT_TYPE_DELETED", ENTITY, String.valueOf(id), null);
    }

    /** Internal lookup without a permission check; used to show the type name on documents. */
    @Transactional(readOnly = true)
    public String nameOf(long id) {
        return load(id).getName();
    }

    private DocumentType load(long id) {
        return repository.findById(id).orElseThrow(() -> new DocumentTypeNotFoundException(id));
    }

    private static DocumentTypeDto toDto(DocumentType type) {
        return new DocumentTypeDto(type.getId(), type.getName(), type.getDescription());
    }

    private static void validate(DocumentTypeRequest request) {
        if (request.name() == null || request.name().isBlank()) {
            throw new IllegalArgumentException("Document type name is required");
        }
    }
}
