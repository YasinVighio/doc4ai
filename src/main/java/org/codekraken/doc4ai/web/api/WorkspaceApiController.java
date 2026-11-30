package org.codekraken.doc4ai.web.api;

import java.util.List;

import org.codekraken.doc4ai.web.dto.UserIdRequest;
import org.codekraken.doc4ai.workspace.WorkspaceService;
import org.codekraken.doc4ai.workspace.dto.WorkspaceDto;
import org.codekraken.doc4ai.workspace.dto.WorkspaceMember;
import org.codekraken.doc4ai.workspace.dto.WorkspaceRequest;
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
@RequestMapping("/api/workspaces")
@RequiredArgsConstructor
class WorkspaceApiController {

    private final WorkspaceService workspaceService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    WorkspaceDto create(Authentication user, @RequestBody WorkspaceRequest request) {
        return workspaceService.createWorkspace(user.getName(), request);
    }

    @GetMapping
    List<WorkspaceDto> list(Authentication user) {
        return workspaceService.listWorkspaces(user.getName());
    }

    @GetMapping("/{id}")
    WorkspaceDto get(Authentication user, @PathVariable long id) {
        return workspaceService.getWorkspace(user.getName(), id);
    }

    @PutMapping("/{id}")
    WorkspaceDto update(Authentication user, @PathVariable long id, @RequestBody WorkspaceRequest request) {
        return workspaceService.updateWorkspace(user.getName(), id, request);
    }

    @GetMapping("/{id}/members")
    List<WorkspaceMember> listMembers(Authentication user, @PathVariable long id) {
        return workspaceService.listMembers(user.getName(), id);
    }

    @PostMapping("/{id}/members")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void addMember(Authentication user, @PathVariable long id, @RequestBody UserIdRequest request) {
        workspaceService.addMember(user.getName(), id, request.userId());
    }

    @DeleteMapping("/{id}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeMember(Authentication user, @PathVariable long id, @PathVariable long userId) {
        workspaceService.removeMember(user.getName(), id, userId);
    }
}
