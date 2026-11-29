package org.codekraken.doc4ai.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.codekraken.doc4ai.FoundationTestSupport;
import org.codekraken.doc4ai.group.dto.GroupSummary;
import org.codekraken.doc4ai.user.dto.UserSummary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PermissionServiceTests extends FoundationTestSupport {

    @Test
    @DisplayName("OUT-14: user is allowed a permission granted by their group")
    void shouldAllow_whenGroupGrantsPermission() {
        createUserWithPermission("editor", "USER", "UPDATE");

        assertThat(permissionService.isAllowed("editor", "USER", "UPDATE")).isTrue();
    }

    @Test
    @DisplayName("OUT-14: permission not granted by any group is denied")
    void shouldDeny_whenPermissionNotGranted() {
        createUserWithPermission("editor", "USER", "UPDATE");

        assertThat(permissionService.isAllowed("editor", "USER", "DELETE")).isFalse();
        assertThat(permissionService.isAllowed("editor", "AUDIT_LOG", "VIEW")).isFalse();
    }

    @Test
    @DisplayName("OUT-14: user without any group is denied")
    void shouldDeny_whenUserHasNoGroup() {
        createUser("Loner", "loner");

        assertThat(permissionService.isAllowed("loner", "USER", "CREATE")).isFalse();
    }

    @Test
    @DisplayName("OUT-14: permission is the union of all the user's groups")
    void shouldAllow_whenAnyOfUsersGroupsGrantsPermission() {
        UserSummary user = createUserWithPermission("multi", "USER", "UPDATE");
        GroupSummary second = groupService.createGroup(SU, "Auditors");
        groupService.grantPermission(SU, second.id(), "AUDIT_LOG", "VIEW");
        groupService.addUser(SU, second.id(), user.id());

        assertThat(permissionService.isAllowed("multi", "USER", "UPDATE")).isTrue();
        assertThat(permissionService.isAllowed("multi", "AUDIT_LOG", "VIEW")).isTrue();
    }

    @Test
    @DisplayName("OUT-14: revoked permission is denied again")
    void shouldDeny_whenPermissionRevoked() {
        UserSummary user = createUser("Editor", "editor");
        GroupSummary group = groupService.createGroup(SU, "Editors");
        groupService.addUser(SU, group.id(), user.id());
        groupService.grantPermission(SU, group.id(), "USER", "UPDATE");

        groupService.revokePermission(SU, group.id(), "USER", "UPDATE");

        assertThat(permissionService.isAllowed("editor", "USER", "UPDATE")).isFalse();
    }

    @Test
    @DisplayName("OUT-14: user removed from group loses its permissions")
    void shouldDeny_whenUserRemovedFromGroup() {
        UserSummary user = createUser("Editor", "editor");
        GroupSummary group = groupService.createGroup(SU, "Editors");
        groupService.grantPermission(SU, group.id(), "USER", "UPDATE");
        groupService.addUser(SU, group.id(), user.id());
        groupService.removeUser(SU, group.id(), user.id());

        assertThat(permissionService.isAllowed("editor", "USER", "UPDATE")).isFalse();
    }

    @Test
    @DisplayName("OUT-15: super user is allowed any permission, even unknown ones")
    void shouldAllowEverything_whenUserIsSuperUser() {
        assertThat(permissionService.isAllowed(SU, "USER", "CREATE")).isTrue();
        assertThat(permissionService.isAllowed(SU, "AUDIT_LOG", "VIEW")).isTrue();
        assertThat(permissionService.isAllowed(SU, "SOMETHING_NEW", "ANYTHING")).isTrue();
    }
}
