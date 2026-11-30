package org.codekraken.doc4ai.web.page;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

import org.codekraken.doc4ai.changerequest.ChangeRequestService;
import org.codekraken.doc4ai.changerequest.domain.RecipientType;
import org.codekraken.doc4ai.changerequest.dto.SubmitChangeRequest;
import org.codekraken.doc4ai.doctype.DocumentTypeService;
import org.codekraken.doc4ai.document.DocumentService;
import org.codekraken.doc4ai.document.SharingService;
import org.codekraken.doc4ai.document.SuggestionService;
import org.codekraken.doc4ai.document.domain.DestinationType;
import org.codekraken.doc4ai.document.domain.RejectionDisposition;
import org.codekraken.doc4ai.document.dto.CreateDocumentRequest;
import org.codekraken.doc4ai.document.dto.DestinationRef;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.document.dto.UpdateDocumentRequest;
import org.codekraken.doc4ai.document.exception.InvalidDocumentStateException;
import org.codekraken.doc4ai.workspace.WorkspaceService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import lombok.RequiredArgsConstructor;

@Controller
@RequiredArgsConstructor
class DocumentPageController {

    private static final String DESTINATION_SEPARATOR = ":";
    private static final String TAG_SEPARATOR = ",";
    private static final String DOCUMENT_REDIRECT = "redirect:/documents/";

    private final DocumentService documentService;
    private final DocumentTypeService documentTypeService;
    private final WorkspaceService workspaceService;
    private final SuggestionService suggestionService;
    private final ChangeRequestService changeRequestService;
    private final SharingService sharingService;

    @GetMapping("/documents/new")
    String newDocumentForm(Authentication user, Model model) {
        model.addAttribute("types", documentTypeService.listAvailableTypes());
        model.addAttribute("workspaces", workspaceService.listWorkspaces(user.getName()));
        return "document-new";
    }

    @PostMapping("/documents")
    String create(Authentication user, @RequestParam String title, @RequestParam long documentTypeId,
            @RequestParam String content, @RequestParam(defaultValue = "") String tags,
            @RequestParam String destination) {
        DocumentDto created = documentService.createDocument(user.getName(), new CreateDocumentRequest(title,
                documentTypeId, content, parseTags(tags), parseDestination(destination)));
        return DOCUMENT_REDIRECT + created.id();
    }

    @GetMapping("/documents/{id}")
    String view(Authentication user, @PathVariable long id, Model model) {
        String username = user.getName();
        model.addAttribute("document", documentService.getDocument(username, id));
        model.addAttribute("rights", documentService.rightsOf(username, id));
        model.addAttribute("versions", documentService.listVersions(username, id));
        model.addAttribute("reviews", documentService.listReviews(username, id));
        model.addAttribute("suggestions", suggestionService.listSuggestions(username, id));
        model.addAttribute("changeRequests", changeRequestService.list(username, id));
        model.addAttribute("recipientTypes", RecipientType.values());
        return "document";
    }

    @GetMapping("/documents/{id}/edit")
    String editForm(Authentication user, @PathVariable long id, Model model) {
        DocumentDto document = documentService.getDocument(user.getName(), id);
        model.addAttribute("document", document);
        model.addAttribute("tagText", String.join(", ", document.tags()));
        model.addAttribute("types", documentTypeService.listAvailableTypes());
        return "document-edit";
    }

    @PostMapping("/documents/{id}/edit")
    String update(Authentication user, @PathVariable long id, @RequestParam String title,
            @RequestParam long documentTypeId, @RequestParam String content,
            @RequestParam(defaultValue = "") String tags) {
        documentService.updateDocument(user.getName(), id,
                new UpdateDocumentRequest(title, documentTypeId, content, parseTags(tags)));
        return DOCUMENT_REDIRECT + id;
    }

    @PostMapping("/documents/{id}/approve")
    String approve(Authentication user, @PathVariable long id) {
        documentService.approveDocument(user.getName(), id);
        return DOCUMENT_REDIRECT + id;
    }

    @PostMapping("/documents/{id}/reject")
    String reject(Authentication user, @PathVariable long id) {
        documentService.rejectDocument(user.getName(), id);
        return DOCUMENT_REDIRECT + id;
    }

    @PostMapping("/documents/{id}/delete")
    String delete(Authentication user, @PathVariable long id) {
        documentService.deleteDocument(user.getName(), id);
        return "redirect:/";
    }

    @PostMapping("/documents/{id}/suggestions")
    String addSuggestion(Authentication user, @PathVariable long id, @RequestParam String proposedContent,
            @RequestParam(defaultValue = "") String comment) {
        suggestionService.addSuggestion(user.getName(), id, proposedContent, comment);
        return DOCUMENT_REDIRECT + id;
    }

    @PostMapping("/documents/{id}/change-requests")
    String submitChangeRequest(Authentication user, @PathVariable long id, @RequestParam String message,
            @RequestParam RecipientType recipientType, @RequestParam(required = false) Long targetUserId) {
        changeRequestService.submit(user.getName(), id, new SubmitChangeRequest(message, recipientType,
                targetUserId));
        return DOCUMENT_REDIRECT + id;
    }

    @PostMapping("/documents/{id}/move")
    String move(Authentication user, @PathVariable long id, @RequestParam DestinationType destinationType,
            @RequestParam(required = false) Long destinationId) {
        documentService.moveDocument(user.getName(), id, new DestinationRef(destinationType, destinationId));
        return DOCUMENT_REDIRECT + id;
    }

    @PostMapping("/documents/{id}/share")
    String share(Authentication user, @PathVariable long id, @RequestParam DestinationType destinationType,
            @RequestParam(required = false) Long destinationId, RedirectAttributes redirect) {
        try {
            sharingService.shareDocument(user.getName(), id, new DestinationRef(destinationType, destinationId));
        } catch (AccessDeniedException | InvalidDocumentStateException e) {
            redirect.addFlashAttribute(ManagementPageController.FLASH_ERROR, e.getMessage());
        }
        return DOCUMENT_REDIRECT + id;
    }

    @PostMapping("/documents/{id}/disposition")
    String chooseDisposition(Authentication user, @PathVariable long id,
            @RequestParam RejectionDisposition disposition) {
        documentService.chooseRejectedDisposition(user.getName(), id, disposition);
        return DOCUMENT_REDIRECT + id;
    }

    @GetMapping("/documents/{id}/versions/{number}")
    String version(Authentication user, @PathVariable long id, @PathVariable int number, Model model) {
        model.addAttribute("document", documentService.getDocument(user.getName(), id));
        model.addAttribute("version", documentService.getVersion(user.getName(), id, number));
        return "document-version";
    }

    @PostMapping("/documents/{id}/change-requests/{changeRequestId}/reassign")
    String reassignChangeRequest(Authentication user, @PathVariable long id, @PathVariable long changeRequestId,
            @RequestParam long userId) {
        changeRequestService.reassign(user.getName(), changeRequestId, userId);
        return DOCUMENT_REDIRECT + id;
    }

    @PostMapping("/documents/{id}/change-requests/{changeRequestId}/complete")
    String completeChangeRequest(Authentication user, @PathVariable long id, @PathVariable long changeRequestId) {
        changeRequestService.complete(user.getName(), changeRequestId);
        return DOCUMENT_REDIRECT + id;
    }

    private static Set<String> parseTags(String text) {
        Set<String> tags = new LinkedHashSet<>();
        Arrays.stream(text.split(TAG_SEPARATOR)).map(String::strip).filter(tag -> !tag.isEmpty()).forEach(tags::add);
        return tags;
    }

    /** The destination select sends "PRIVATE" or "WORKSPACE:12". */
    private static DestinationRef parseDestination(String text) {
        String[] parts = text.split(DESTINATION_SEPARATOR);
        DestinationType type = DestinationType.valueOf(parts[0]);
        Long id = parts.length > 1 ? Long.valueOf(parts[1]) : null;
        return new DestinationRef(type, id);
    }
}
