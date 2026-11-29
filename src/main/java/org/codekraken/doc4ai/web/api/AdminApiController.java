package org.codekraken.doc4ai.web.api;

import java.util.List;

import org.codekraken.doc4ai.audit.AuditService;
import org.codekraken.doc4ai.audit.dto.AuditRecord;
import org.codekraken.doc4ai.group.UserGroupService;
import org.codekraken.doc4ai.group.dto.GroupSummary;
import org.codekraken.doc4ai.settings.SettingsService;
import org.codekraken.doc4ai.settings.dto.AppSettingsDto;
import org.codekraken.doc4ai.user.UserService;
import org.codekraken.doc4ai.user.dto.UserSummary;
import org.codekraken.doc4ai.web.dto.CreateUserRequest;
import org.codekraken.doc4ai.web.dto.NameRequest;
import org.codekraken.doc4ai.web.dto.PasswordRequest;
import org.codekraken.doc4ai.web.dto.PermissionRequest;
import org.codekraken.doc4ai.web.dto.UserIdRequest;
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

/** Super User only; the security chain guards /api/admin and the services check again. */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
class AdminApiController {

    private final UserService userService;
    private final UserGroupService groupService;
    private final SettingsService settingsService;
    private final AuditService auditService;

    @GetMapping("/users")
    List<UserSummary> listUsers(Authentication user) {
        return userService.listUsers(user.getName());
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    UserSummary createUser(Authentication user, @RequestBody CreateUserRequest request) {
        return userService.createUser(user.getName(), request.name(), request.username(), request.password());
    }

    @PostMapping("/users/{id}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void resetPassword(Authentication user, @PathVariable long id, @RequestBody PasswordRequest request) {
        userService.resetPassword(user.getName(), id, request.password());
    }

    @PostMapping("/users/{id}/deactivate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deactivateUser(Authentication user, @PathVariable long id) {
        userService.deactivateUser(user.getName(), id);
    }

    @PostMapping("/users/{id}/reactivate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reactivateUser(Authentication user, @PathVariable long id) {
        userService.reactivateUser(user.getName(), id);
    }

    @DeleteMapping("/users/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteUser(Authentication user, @PathVariable long id) {
        userService.deleteUser(user.getName(), id);
    }

    @GetMapping("/groups")
    List<GroupSummary> listGroups(Authentication user) {
        return groupService.listGroups(user.getName());
    }

    @PostMapping("/groups")
    @ResponseStatus(HttpStatus.CREATED)
    GroupSummary createGroup(Authentication user, @RequestBody NameRequest request) {
        return groupService.createGroup(user.getName(), request.name());
    }

    @DeleteMapping("/groups/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteGroup(Authentication user, @PathVariable long id) {
        groupService.deleteGroup(user.getName(), id);
    }

    @PostMapping("/groups/{id}/members")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void addMember(Authentication user, @PathVariable long id, @RequestBody UserIdRequest request) {
        groupService.addUser(user.getName(), id, request.userId());
    }

    @DeleteMapping("/groups/{id}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeMember(Authentication user, @PathVariable long id, @PathVariable long userId) {
        groupService.removeUser(user.getName(), id, userId);
    }

    @PostMapping("/groups/{id}/permissions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void grantPermission(Authentication user, @PathVariable long id, @RequestBody PermissionRequest request) {
        groupService.grantPermission(user.getName(), id, request.entity(), request.action());
    }

    @DeleteMapping("/groups/{id}/permissions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void revokePermission(Authentication user, @PathVariable long id, @RequestBody PermissionRequest request) {
        groupService.revokePermission(user.getName(), id, request.entity(), request.action());
    }

    @GetMapping("/settings")
    AppSettingsDto getSettings(Authentication user) {
        return settingsService.getSettings(user.getName());
    }

    @PutMapping("/settings")
    AppSettingsDto updateSettings(Authentication user, @RequestBody AppSettingsDto settings) {
        return settingsService.updateSettings(user.getName(), settings);
    }

    @GetMapping("/audit")
    List<AuditRecord> audit(Authentication user) {
        return auditService.findAll(user.getName());
    }
}
