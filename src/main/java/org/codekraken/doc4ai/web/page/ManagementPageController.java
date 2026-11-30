package org.codekraken.doc4ai.web.page;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.codekraken.doc4ai.docgroup.DocGroupService;
import org.codekraken.doc4ai.docgroup.dto.DocGroupDto;
import org.codekraken.doc4ai.docgroup.dto.DocGroupRequest;
import org.codekraken.doc4ai.docgroup.exception.DocGroupNotEmptyException;
import org.codekraken.doc4ai.doctype.DocumentTypeService;
import org.codekraken.doc4ai.doctype.dto.DocumentTypeRequest;
import org.codekraken.doc4ai.doctype.exception.DocumentTypeInUseException;
import org.codekraken.doc4ai.document.DocumentSearchService;
import org.codekraken.doc4ai.document.SharingService;
import org.codekraken.doc4ai.document.domain.DestinationType;
import org.codekraken.doc4ai.document.dto.DestinationRef;
import org.codekraken.doc4ai.document.exception.InvalidDocumentStateException;
import org.codekraken.doc4ai.privategroup.PrivateGroupService;
import org.codekraken.doc4ai.security.PermissionService;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.workspace.WorkspaceService;
import org.codekraken.doc4ai.workspace.domain.PublishingMode;
import org.codekraken.doc4ai.workspace.dto.WorkspaceRequest;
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

/** Forms for managing workspaces, doc groups, document types and private groups, plus tag search. */
@Controller
@RequiredArgsConstructor
class ManagementPageController {

    static final String FLASH_ERROR = "flashError";

    private static final String TAG_SEPARATOR = ",";
    private static final String DOC_GROUP_REDIRECT = "redirect:/doc-groups/";
    private static final String WORKSPACE_REDIRECT = "redirect:/workspaces/";
    private static final String TYPES_REDIRECT = "redirect:/document-types";
    private static final String PRIVATE_REDIRECT = "redirect:/private";

    private final WorkspaceService workspaceService;
    private final DocGroupService docGroupService;
    private final DocumentTypeService documentTypeService;
    private final PrivateGroupService privateGroupService;
    private final SharingService sharingService;
    private final DocumentSearchService searchService;
    private final PermissionService permissionService;

    // ---- workspaces

    @GetMapping("/workspaces/new")
    String newWorkspaceForm(Authentication user, Model model) {
        permissionService.requireAllowed(user.getName(), "WORKSPACE", "CREATE", Scope.global());
        model.addAttribute("formAction", "/workspaces");
        model.addAttribute("modes", PublishingMode.values());
        return "workspace-form";
    }

    @PostMapping("/workspaces")
    String createWorkspace(Authentication user, @RequestParam String name,
            @RequestParam(defaultValue = "") String description, @RequestParam PublishingMode publishingMode) {
        var created = workspaceService.createWorkspace(user.getName(),
                new WorkspaceRequest(name, description, publishingMode));
        return WORKSPACE_REDIRECT + created.id();
    }

    @GetMapping("/workspaces/{id}/edit")
    String editWorkspaceForm(Authentication user, @PathVariable long id, Model model) {
        permissionService.requireAllowed(user.getName(), "WORKSPACE", "UPDATE", Scope.workspace(id));
        model.addAttribute("workspace", workspaceService.getWorkspace(user.getName(), id));
        model.addAttribute("formAction", "/workspaces/" + id + "/edit");
        model.addAttribute("modes", PublishingMode.values());
        return "workspace-form";
    }

    @PostMapping("/workspaces/{id}/edit")
    String updateWorkspace(Authentication user, @PathVariable long id, @RequestParam String name,
            @RequestParam(defaultValue = "") String description, @RequestParam PublishingMode publishingMode) {
        workspaceService.updateWorkspace(user.getName(), id, new WorkspaceRequest(name, description, publishingMode));
        return WORKSPACE_REDIRECT + id;
    }

    @PostMapping("/workspaces/{id}/members")
    String addWorkspaceMember(Authentication user, @PathVariable long id,
            @RequestParam(required = false) Long userId, RedirectAttributes redirect) {
        if (Objects.isNull(userId)) {
            redirect.addFlashAttribute(FLASH_ERROR, "Choose a user from the suggestions");
            return WORKSPACE_REDIRECT + id;
        }

        workspaceService.addMember(user.getName(), id, userId);
        return WORKSPACE_REDIRECT + id;
    }

    @PostMapping("/workspaces/{id}/members/{userId}/delete")
    String removeWorkspaceMember(Authentication user, @PathVariable long id, @PathVariable long userId) {
        workspaceService.removeMember(user.getName(), id, userId);
        return WORKSPACE_REDIRECT + id;
    }

    // ---- doc groups

    @GetMapping("/workspaces/{workspaceId}/doc-groups/new")
    String newDocGroupForm(Authentication user, @PathVariable long workspaceId, Model model) {
        permissionService.requireAllowed(user.getName(), "DOC_GROUP", "CREATE", Scope.workspace(workspaceId));
        model.addAttribute("formAction", "/workspaces/" + workspaceId + "/doc-groups");
        model.addAttribute("modes", PublishingMode.values());
        return "doc-group-form";
    }

    @PostMapping("/workspaces/{workspaceId}/doc-groups")
    String createDocGroup(Authentication user, @PathVariable long workspaceId, @RequestParam String name,
            @RequestParam(defaultValue = "") String description,
            @RequestParam(required = false) PublishingMode publishingMode) {
        DocGroupDto created = docGroupService.createDocGroup(user.getName(), workspaceId,
                new DocGroupRequest(name, description, publishingMode));
        return DOC_GROUP_REDIRECT + created.id();
    }

    @GetMapping("/doc-groups/{id}/edit")
    String editDocGroupForm(Authentication user, @PathVariable long id, Model model) {
        permissionService.requireAllowed(user.getName(), "DOC_GROUP", "UPDATE", Scope.docGroup(id));
        model.addAttribute("docGroup", docGroupService.getDocGroup(user.getName(), id));
        model.addAttribute("formAction", "/doc-groups/" + id + "/edit");
        model.addAttribute("modes", PublishingMode.values());
        return "doc-group-form";
    }

    @PostMapping("/doc-groups/{id}/edit")
    String updateDocGroup(Authentication user, @PathVariable long id, @RequestParam String name,
            @RequestParam(defaultValue = "") String description,
            @RequestParam(required = false) PublishingMode publishingMode) {
        docGroupService.updateDocGroup(user.getName(), id, new DocGroupRequest(name, description, publishingMode));
        return DOC_GROUP_REDIRECT + id;
    }

    @PostMapping("/doc-groups/{id}/delete")
    String deleteDocGroup(Authentication user, @PathVariable long id, RedirectAttributes redirect) {
        long workspaceId = docGroupService.getDocGroup(user.getName(), id).workspaceId();
        try {
            docGroupService.deleteDocGroup(user.getName(), id);
        } catch (DocGroupNotEmptyException e) {
            redirect.addFlashAttribute(FLASH_ERROR, e.getMessage());
            return DOC_GROUP_REDIRECT + id;
        }
        return WORKSPACE_REDIRECT + workspaceId;
    }

    // ---- document types

    @GetMapping("/document-types")
    String documentTypes(Authentication user, Model model) {
        String username = user.getName();
        model.addAttribute("types", documentTypeService.listDocumentTypes(username));
        model.addAttribute("canCreateType", isTypeActionAllowed(username, "CREATE"));
        model.addAttribute("canUpdateType", isTypeActionAllowed(username, "UPDATE"));
        model.addAttribute("canDeleteType", isTypeActionAllowed(username, "DELETE"));
        return "document-types";
    }

    @PostMapping("/document-types")
    String createDocumentType(Authentication user, @RequestParam String name,
            @RequestParam(defaultValue = "") String description) {
        documentTypeService.createDocumentType(user.getName(), new DocumentTypeRequest(name, description));
        return TYPES_REDIRECT;
    }

    @PostMapping("/document-types/{id}")
    String updateDocumentType(Authentication user, @PathVariable long id, @RequestParam String name,
            @RequestParam(defaultValue = "") String description) {
        documentTypeService.updateDocumentType(user.getName(), id, new DocumentTypeRequest(name, description));
        return TYPES_REDIRECT;
    }

    @PostMapping("/document-types/{id}/delete")
    String deleteDocumentType(Authentication user, @PathVariable long id, RedirectAttributes redirect) {
        try {
            documentTypeService.deleteDocumentType(user.getName(), id);
        } catch (DocumentTypeInUseException e) {
            redirect.addFlashAttribute(FLASH_ERROR, e.getMessage());
        }
        return TYPES_REDIRECT;
    }

    // ---- private groups

    @PostMapping("/private-groups")
    String createPrivateGroup(Authentication user, @RequestParam String name) {
        privateGroupService.createPrivateGroup(user.getName(), name);
        return PRIVATE_REDIRECT;
    }

    @PostMapping("/private-groups/{id}")
    String renamePrivateGroup(Authentication user, @PathVariable long id, @RequestParam String name) {
        privateGroupService.renamePrivateGroup(user.getName(), id, name);
        return PRIVATE_REDIRECT;
    }

    @PostMapping("/private-groups/{id}/delete")
    String deletePrivateGroup(Authentication user, @PathVariable long id) {
        privateGroupService.deletePrivateGroup(user.getName(), id);
        return PRIVATE_REDIRECT;
    }

    @PostMapping("/private-groups/{id}/share")
    String sharePrivateGroup(Authentication user, @PathVariable long id, @RequestParam DestinationType destinationType,
            @RequestParam(required = false) Long destinationId, RedirectAttributes redirect) {
        try {
            sharingService.sharePrivateGroup(user.getName(), id, new DestinationRef(destinationType, destinationId));
        } catch (AccessDeniedException | InvalidDocumentStateException e) {
            redirect.addFlashAttribute(FLASH_ERROR, e.getMessage());
        }
        return PRIVATE_REDIRECT;
    }

    // ---- search

    @GetMapping("/search")
    String search(Authentication user, @RequestParam(defaultValue = "") String tags, Model model) {
        Set<String> wanted = Arrays.stream(tags.split(TAG_SEPARATOR)).map(String::strip)
                .filter(tag -> !tag.isEmpty()).collect(Collectors.toCollection(LinkedHashSet::new));
        model.addAttribute("tags", String.join(", ", wanted));
        model.addAttribute("documents",
                wanted.isEmpty() ? List.of() : searchService.searchByTags(user.getName(), wanted));
        return "search";
    }

    private boolean isTypeActionAllowed(String username, String action) {
        return permissionService.isAllowed(username, "DOCUMENT_TYPE", action);
    }
}
