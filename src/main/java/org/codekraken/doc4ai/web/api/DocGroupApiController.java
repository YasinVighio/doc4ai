package org.codekraken.doc4ai.web.api;

import java.util.List;

import org.codekraken.doc4ai.docgroup.DocGroupService;
import org.codekraken.doc4ai.docgroup.dto.DocGroupDto;
import org.codekraken.doc4ai.docgroup.dto.DocGroupRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
class DocGroupApiController {

    private final DocGroupService docGroupService;

    @PostMapping("/api/workspaces/{workspaceId}/doc-groups")
    @ResponseStatus(HttpStatus.CREATED)
    DocGroupDto create(Authentication user, @PathVariable long workspaceId, @RequestBody DocGroupRequest request) {
        return docGroupService.createDocGroup(user.getName(), workspaceId, request);
    }

    @GetMapping("/api/workspaces/{workspaceId}/doc-groups")
    List<DocGroupDto> list(Authentication user, @PathVariable long workspaceId) {
        return docGroupService.listDocGroups(user.getName(), workspaceId);
    }

    @GetMapping("/api/doc-groups/{id}")
    DocGroupDto get(Authentication user, @PathVariable long id) {
        return docGroupService.getDocGroup(user.getName(), id);
    }

    @PutMapping("/api/doc-groups/{id}")
    DocGroupDto update(Authentication user, @PathVariable long id, @RequestBody DocGroupRequest request) {
        return docGroupService.updateDocGroup(user.getName(), id, request);
    }

    @DeleteMapping("/api/doc-groups/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(Authentication user, @PathVariable long id) {
        docGroupService.deleteDocGroup(user.getName(), id);
    }
}
