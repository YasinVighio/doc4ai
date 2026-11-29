package org.codekraken.doc4ai.web.api;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.codekraken.doc4ai.changerequest.ChangeRequestService;
import org.codekraken.doc4ai.changerequest.dto.ChangeRequestDto;
import org.codekraken.doc4ai.changerequest.dto.SubmitChangeRequest;
import org.codekraken.doc4ai.document.DocumentExportService;
import org.codekraken.doc4ai.document.DocumentService;
import org.codekraken.doc4ai.document.SharingService;
import org.codekraken.doc4ai.document.SuggestionService;
import org.codekraken.doc4ai.document.domain.DestinationType;
import org.codekraken.doc4ai.document.dto.CreateDocumentRequest;
import org.codekraken.doc4ai.document.dto.DestinationRef;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.document.dto.ExportFile;
import org.codekraken.doc4ai.document.dto.ReviewDto;
import org.codekraken.doc4ai.document.dto.SuggestionDto;
import org.codekraken.doc4ai.document.dto.UpdateDocumentRequest;
import org.codekraken.doc4ai.document.dto.VersionDto;
import org.codekraken.doc4ai.web.dto.DispositionRequest;
import org.codekraken.doc4ai.web.dto.SuggestionRequest;
import org.codekraken.doc4ai.web.dto.UserIdRequest;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
class DocumentApiController {

    private static final String MARKDOWN_FORMAT = "md";
    private static final String ZIP_FORMAT = "zip";

    private final DocumentService documentService;
    private final SharingService sharingService;
    private final SuggestionService suggestionService;
    private final ChangeRequestService changeRequestService;
    private final DocumentExportService exportService;

    @PostMapping("/documents")
    @ResponseStatus(HttpStatus.CREATED)
    DocumentDto create(Authentication user, @RequestBody CreateDocumentRequest request) {
        return documentService.createDocument(user.getName(), request);
    }

    @GetMapping("/documents")
    List<DocumentDto> list(Authentication user, @RequestParam(required = false) DestinationType destinationType,
            @RequestParam(required = false) Long destinationId) {
        if (destinationType == null) {
            return documentService.listAccessibleDocuments(user.getName());
        }

        return documentService.listDocuments(user.getName(), new DestinationRef(destinationType, destinationId));
    }

    @GetMapping("/documents/{id}")
    DocumentDto get(Authentication user, @PathVariable long id) {
        return documentService.getDocument(user.getName(), id);
    }

    @PutMapping("/documents/{id}")
    DocumentDto update(Authentication user, @PathVariable long id, @RequestBody UpdateDocumentRequest request) {
        return documentService.updateDocument(user.getName(), id, request);
    }

    @DeleteMapping("/documents/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(Authentication user, @PathVariable long id) {
        documentService.deleteDocument(user.getName(), id);
    }

    @PostMapping("/documents/{id}/approve")
    DocumentDto approve(Authentication user, @PathVariable long id) {
        return documentService.approveDocument(user.getName(), id);
    }

    @PostMapping("/documents/{id}/reject")
    DocumentDto reject(Authentication user, @PathVariable long id) {
        return documentService.rejectDocument(user.getName(), id);
    }

    @PostMapping("/documents/{id}/disposition")
    DocumentDto chooseDisposition(Authentication user, @PathVariable long id,
            @RequestBody DispositionRequest request) {
        return documentService.chooseRejectedDisposition(user.getName(), id, request.disposition());
    }

    @PostMapping("/documents/{id}/move")
    DocumentDto move(Authentication user, @PathVariable long id, @RequestBody DestinationRef destination) {
        return documentService.moveDocument(user.getName(), id, destination);
    }

    @PostMapping("/documents/{id}/share")
    DocumentDto share(Authentication user, @PathVariable long id, @RequestBody DestinationRef destination) {
        return sharingService.shareDocument(user.getName(), id, destination);
    }

    @GetMapping("/documents/{id}/versions")
    List<VersionDto> listVersions(Authentication user, @PathVariable long id) {
        return documentService.listVersions(user.getName(), id);
    }

    @GetMapping("/documents/{id}/versions/{number}")
    VersionDto getVersion(Authentication user, @PathVariable long id, @PathVariable int number) {
        return documentService.getVersion(user.getName(), id, number);
    }

    @GetMapping("/documents/{id}/reviews")
    List<ReviewDto> listReviews(Authentication user, @PathVariable long id) {
        return documentService.listReviews(user.getName(), id);
    }

    @PostMapping("/documents/{id}/suggestions")
    @ResponseStatus(HttpStatus.CREATED)
    SuggestionDto addSuggestion(Authentication user, @PathVariable long id, @RequestBody SuggestionRequest request) {
        return suggestionService.addSuggestion(user.getName(), id, request.proposedContent(), request.comment());
    }

    @GetMapping("/documents/{id}/suggestions")
    List<SuggestionDto> listSuggestions(Authentication user, @PathVariable long id) {
        return suggestionService.listSuggestions(user.getName(), id);
    }

    @PostMapping("/suggestions/{id}/apply")
    DocumentDto applySuggestion(Authentication user, @PathVariable long id) {
        return suggestionService.applySuggestion(user.getName(), id);
    }

    @PostMapping("/documents/{id}/change-requests")
    @ResponseStatus(HttpStatus.CREATED)
    ChangeRequestDto submitChangeRequest(Authentication user, @PathVariable long id,
            @RequestBody SubmitChangeRequest request) {
        return changeRequestService.submit(user.getName(), id, request);
    }

    @GetMapping("/documents/{id}/change-requests")
    List<ChangeRequestDto> listChangeRequests(Authentication user, @PathVariable long id) {
        return changeRequestService.list(user.getName(), id);
    }

    @PostMapping("/change-requests/{id}/reassign")
    ChangeRequestDto reassignChangeRequest(Authentication user, @PathVariable long id,
            @RequestBody UserIdRequest request) {
        return changeRequestService.reassign(user.getName(), id, request.userId());
    }

    @PostMapping("/change-requests/{id}/complete")
    ChangeRequestDto completeChangeRequest(Authentication user, @PathVariable long id) {
        return changeRequestService.complete(user.getName(), id);
    }

    @GetMapping("/documents/{id}/export")
    ResponseEntity<byte[]> export(Authentication user, @PathVariable long id,
            @RequestParam(defaultValue = MARKDOWN_FORMAT) String format) {
        ExportFile file = switch (format) {
            case MARKDOWN_FORMAT -> exportService.exportContent(user.getName(), id);
            case ZIP_FORMAT -> exportService.exportComplete(user.getName(), id);
            default -> throw new IllegalArgumentException("Unsupported export format: " + format);
        };
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(file.filename(), StandardCharsets.UTF_8)
                .build();

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.parseMediaType(file.contentType()))
                .body(file.bytes());
    }
}
