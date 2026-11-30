package org.codekraken.doc4ai.web.page;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import lombok.RequiredArgsConstructor;

/** Admin Panel pages; the security chain restricts /admin to the Super User and the services check again. */
@Controller
@RequiredArgsConstructor
class AdminPageController {

    private static final String USERS_REDIRECT = "redirect:/admin/users";
    private static final String GROUPS_REDIRECT = "redirect:/admin/groups";
    private static final String SCOPE_SEPARATOR = "@";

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
        Map<Long, UserSummary> userById = users.stream()
                .collect(Collectors.toMap(UserSummary::id, Function.identity()));

        model.addAttribute("groups", groupService.listGroups(user.getName()).stream()
                .map(group -> toView(group, userById))
                .toList());
        model.addAttribute("catalog", PermissionCatalog.ACTIONS_BY_ENTITY);
        return "admin/groups";
    }

    @PostMapping("/admin/groups")
    String createGroup(Authentication user, @RequestParam String name) {
        groupService.createGroup(user.getName(), name);
        return GROUPS_REDIRECT;
    }

    @PostMapping("/admin/groups/{id}/members")
    String addMember(Authentication user, @PathVariable long id, @RequestParam(required = false) Long userId,
            RedirectAttributes redirect) {
        if (Objects.isNull(userId)) {
            redirect.addFlashAttribute(ManagementPageController.FLASH_ERROR, "Choose a user from the suggestions");
            return GROUPS_REDIRECT;
        }

        groupService.addUser(user.getName(), id, userId);
        return GROUPS_REDIRECT;
    }

    @PostMapping("/admin/groups/{id}/members/{userId}/delete")
    String removeMember(Authentication user, @PathVariable long id, @PathVariable long userId) {
        groupService.removeUser(user.getName(), id, userId);
        return GROUPS_REDIRECT;
    }

    @PostMapping("/admin/groups/{id}/permissions")
    String savePermissions(Authentication user, @PathVariable long id,
            @RequestParam(name = "permission", required = false) List<String> selected) {
        java.util.Set<String> wanted = selected == null ? java.util.Set.of() : new java.util.HashSet<>(selected);
        java.util.Set<String> current = groupService.permissionsOf(id);
        for (String permission : PermissionCatalog.all()) {
            String[] parts = permission.split(":", 2);
            boolean has = current.contains(permission);
            if (wanted.contains(permission) && !has) {
                groupService.grantPermission(user.getName(), id, parts[0], parts[1]);
            } else if (!wanted.contains(permission) && has) {
                groupService.revokePermission(user.getName(), id, parts[0], parts[1]);
            }
        }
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

    private GroupView toView(GroupSummary group, Map<Long, UserSummary> userById) {
        List<UserSummary> members = groupService.memberIds(group.id()).stream()
                .map(userById::get)
                .filter(Objects::nonNull)
                .sorted(Comparator.comparing(UserSummary::username))
                .toList();
        Set<String> permissions = groupService.permissionsOf(group.id());

        Set<String> global = permissions.stream()
                .filter(permission -> !permission.contains(SCOPE_SEPARATOR))
                .collect(Collectors.toSet());

        return new GroupView(group.id(), group.name(), members, labelsByEntity(permissions), permissions.size(),
                global);
    }

    /** "DOCUMENT:CREATE@WORKSPACE:3" becomes DOCUMENT -> "CREATE in WORKSPACE 3"; global grants keep the action. */
    private static Map<String, List<String>> labelsByEntity(Set<String> permissions) {
        Map<String, List<String>> labels = new TreeMap<>();
        for (String permission : permissions.stream().sorted().toList()) {
            String[] grantAndScope = permission.split(SCOPE_SEPARATOR, 2);
            String[] entityAndAction = grantAndScope[0].split(":", 2);
            String label = 1 == grantAndScope.length
                    ? entityAndAction[1]
                    : entityAndAction[1] + " in " + grantAndScope[1].replace(':', ' ');
            labels.computeIfAbsent(entityAndAction[0], entity -> new ArrayList<>()).add(label);
        }
        return labels;
    }
}
