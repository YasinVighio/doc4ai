package org.codekraken.doc4ai.web.page;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.codekraken.doc4ai.audit.AuditService;
import org.codekraken.doc4ai.group.UserGroupService;
import org.codekraken.doc4ai.group.dto.GroupSummary;
import org.codekraken.doc4ai.settings.SettingsService;
import org.codekraken.doc4ai.settings.dto.AppSettingsDto;
import org.codekraken.doc4ai.user.UserService;
import org.codekraken.doc4ai.user.dto.UserSummary;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import lombok.RequiredArgsConstructor;

/** Admin Panel pages; the security chain restricts /admin to the Super User and the services check again. */
@Controller
@RequiredArgsConstructor
class AdminPageController {

    private static final String USERS_REDIRECT = "redirect:/admin/users";
    private static final String GROUPS_REDIRECT = "redirect:/admin/groups";

    private final UserService userService;
    private final UserGroupService groupService;
    private final SettingsService settingsService;
    private final AuditService auditService;

    @GetMapping("/admin")
    String index() {
        return "admin/index";
    }

    @GetMapping("/admin/users")
    String users(Authentication user, Model model) {
        model.addAttribute("users", userService.listUsers(user.getName()));
        return "admin/users";
    }

    @PostMapping("/admin/users")
    String createUser(Authentication user, @RequestParam String name, @RequestParam String username,
            @RequestParam String password) {
        userService.createUser(user.getName(), name, username, password);
        return USERS_REDIRECT;
    }

    @PostMapping("/admin/users/{id}/password")
    String resetPassword(Authentication user, @PathVariable long id, @RequestParam String password) {
        userService.resetPassword(user.getName(), id, password);
        return USERS_REDIRECT;
    }

    @PostMapping("/admin/users/{id}/deactivate")
    String deactivateUser(Authentication user, @PathVariable long id) {
        userService.deactivateUser(user.getName(), id);
        return USERS_REDIRECT;
    }

    @PostMapping("/admin/users/{id}/reactivate")
    String reactivateUser(Authentication user, @PathVariable long id) {
        userService.reactivateUser(user.getName(), id);
        return USERS_REDIRECT;
    }

    @GetMapping("/admin/groups")
    String groups(Authentication user, Model model) {
        List<UserSummary> users = userService.listUsers(user.getName());
        Map<Long, String> usernameById = users.stream()
                .collect(Collectors.toMap(UserSummary::id, UserSummary::username));

        model.addAttribute("groups", groupService.listGroups(user.getName()).stream()
                .map(group -> toView(group, usernameById))
                .toList());
        model.addAttribute("users", users);
        return "admin/groups";
    }

    @PostMapping("/admin/groups")
    String createGroup(Authentication user, @RequestParam String name) {
        groupService.createGroup(user.getName(), name);
        return GROUPS_REDIRECT;
    }

    @PostMapping("/admin/groups/{id}/members")
    String addMember(Authentication user, @PathVariable long id, @RequestParam long userId) {
        groupService.addUser(user.getName(), id, userId);
        return GROUPS_REDIRECT;
    }

    @PostMapping("/admin/groups/{id}/permissions")
    String grantPermission(Authentication user, @PathVariable long id, @RequestParam String entity,
            @RequestParam String action) {
        groupService.grantPermission(user.getName(), id, entity, action);
        return GROUPS_REDIRECT;
    }

    @GetMapping("/admin/settings")
    String settings(Authentication user, Model model) {
        model.addAttribute("settings", settingsService.getSettings(user.getName()));
        return "admin/settings";
    }

    @PostMapping("/admin/settings")
    String updateSettings(Authentication user, @RequestParam String dateFormat,
            @RequestParam int rejectedRetentionDays, @RequestParam(defaultValue = "false") boolean cleanupEnabled,
            @RequestParam String logLevel) {
        settingsService.updateSettings(user.getName(),
                new AppSettingsDto(dateFormat, rejectedRetentionDays, cleanupEnabled, logLevel));
        return "redirect:/admin/settings";
    }

    @GetMapping("/admin/audit")
    String audit(Authentication user, Model model) {
        model.addAttribute("records", auditService.findAll(user.getName()));
        return "admin/audit";
    }

    private GroupView toView(GroupSummary group, Map<Long, String> usernameById) {
        List<String> memberNames = groupService.memberIds(group.id()).stream()
                .map(id -> usernameById.getOrDefault(id, String.valueOf(id)))
                .sorted()
                .toList();
        List<String> permissions = groupService.permissionsOf(group.id()).stream().sorted().toList();

        return new GroupView(group.id(), group.name(), memberNames, permissions);
    }
}
