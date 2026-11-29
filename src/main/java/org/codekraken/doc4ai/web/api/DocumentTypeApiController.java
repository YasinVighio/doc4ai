package org.codekraken.doc4ai.web.api;

import java.util.List;

import org.codekraken.doc4ai.doctype.DocumentTypeService;
import org.codekraken.doc4ai.doctype.dto.DocumentTypeDto;
import org.codekraken.doc4ai.doctype.dto.DocumentTypeRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/document-types")
@RequiredArgsConstructor
class DocumentTypeApiController {

    private final DocumentTypeService documentTypeService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    DocumentTypeDto create(Authentication user, @RequestBody DocumentTypeRequest request) {
        return documentTypeService.createDocumentType(user.getName(), request);
    }

    @GetMapping
    List<DocumentTypeDto> list() {
        return documentTypeService.listAvailableTypes();
    }

    @GetMapping("/{id}")
    DocumentTypeDto get(Authentication user, @PathVariable long id) {
        return documentTypeService.getDocumentType(user.getName(), id);
    }

    @PutMapping("/{id}")
    DocumentTypeDto update(Authentication user, @PathVariable long id, @RequestBody DocumentTypeRequest request) {
        return documentTypeService.updateDocumentType(user.getName(), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(Authentication user, @PathVariable long id) {
        documentTypeService.deleteDocumentType(user.getName(), id);
    }
}
