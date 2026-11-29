package org.codekraken.doc4ai.web.api;

import java.util.List;

import org.codekraken.doc4ai.privategroup.PrivateGroupService;
import org.codekraken.doc4ai.privategroup.dto.PrivateGroupDto;
import org.codekraken.doc4ai.web.dto.NameRequest;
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
@RequestMapping("/api/private-groups")
@RequiredArgsConstructor
class PrivateGroupApiController {

    private final PrivateGroupService privateGroupService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    PrivateGroupDto create(Authentication user, @RequestBody NameRequest request) {
        return privateGroupService.createPrivateGroup(user.getName(), request.name());
    }

    @GetMapping
    List<PrivateGroupDto> list(Authentication user) {
        return privateGroupService.listPrivateGroups(user.getName());
    }

    @PutMapping("/{id}")
    PrivateGroupDto rename(Authentication user, @PathVariable long id, @RequestBody NameRequest request) {
        return privateGroupService.renamePrivateGroup(user.getName(), id, request.name());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(Authentication user, @PathVariable long id) {
        privateGroupService.deletePrivateGroup(user.getName(), id);
    }
}
