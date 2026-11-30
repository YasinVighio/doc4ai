package org.codekraken.doc4ai.web.page;

import org.codekraken.doc4ai.docgroup.DocGroupService;
import org.codekraken.doc4ai.document.DocumentService;
import org.codekraken.doc4ai.document.domain.DestinationType;
import org.codekraken.doc4ai.document.dto.DestinationRef;
import org.codekraken.doc4ai.privategroup.PrivateGroupService;
import org.codekraken.doc4ai.security.PermissionService;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.workspace.WorkspaceService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import lombok.RequiredArgsConstructor;

/** Read-only browsing: workspaces, doc groups and the user's private area. */
@Controller
@RequiredArgsConstructor
class BrowsePageController {

    private final WorkspaceService workspaceService;
    private final DocGroupService docGroupService;
    private final DocumentService documentService;
    private final PrivateGroupService privateGroupService;
    private final PermissionService permissionService;

    @GetMapping("/")
    String home(Authentication user, Model model) {
        model.addAttribute("workspaces", workspaceService.listWorkspaces(user.getName()));
        return "home";
    }

    @GetMapping("/workspaces/{id}")
    String workspace(Authentication user, @PathVariable long id, Model model) {
        String username = user.getName();
        Scope scope = Scope.workspace(id);
        model.addAttribute("workspace", workspaceService.getWorkspace(username, id));
        model.addAttribute("docGroups", docGroupService.listDocGroups(username, id));
        model.addAttribute("documents",
                documentService.listDocuments(username, new DestinationRef(DestinationType.WORKSPACE, id)));
        model.addAttribute("members", workspaceService.listMembers(username, id));
        model.addAttribute("canUpdateWorkspace", permissionService.isAllowed(username, "WORKSPACE", "UPDATE", scope));
        model.addAttribute("canCreateDocGroup", permissionService.isAllowed(username, "DOC_GROUP", "CREATE", scope));
        return "workspace";
    }

    @GetMapping("/doc-groups/{id}")
    String docGroup(Authentication user, @PathVariable long id, Model model) {
        String username = user.getName();
        Scope scope = Scope.docGroup(id);
        model.addAttribute("docGroup", docGroupService.getDocGroup(username, id));
        model.addAttribute("documents",
                documentService.listDocuments(username, new DestinationRef(DestinationType.DOC_GROUP, id)));
        model.addAttribute("canUpdateDocGroup", permissionService.isAllowed(username, "DOC_GROUP", "UPDATE", scope));
        model.addAttribute("canDeleteDocGroup", permissionService.isAllowed(username, "DOC_GROUP", "DELETE", scope));
        return "doc-group";
    }

    @GetMapping("/private")
    String privateArea(Authentication user, Model model) {
        model.addAttribute("privateGroups", privateGroupService.listPrivateGroups(user.getName()));
        model.addAttribute("documents",
                documentService.listDocuments(user.getName(), new DestinationRef(DestinationType.PRIVATE, null)));
        return "private";
    }
}
