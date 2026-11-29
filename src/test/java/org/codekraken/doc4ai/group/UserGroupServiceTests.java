package org.codekraken.doc4ai.group;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.codekraken.doc4ai.FoundationTestSupport;
import org.codekraken.doc4ai.group.dto.GroupSummary;
import org.codekraken.doc4ai.group.exception.GroupHasMembersException;
import org.codekraken.doc4ai.user.dto.UserSummary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

class UserGroupServiceTests extends FoundationTestSupport {

    private static final String DEFAULT_GROUP = "Default View Only";

    @Test
    @DisplayName("OUT-13: super user creates a group and grants permissions that the group stores")
    void shouldStorePermissions_whenSuperUserGrantsThem() {
        GroupSummary group = groupService.createGroup(SU, "Editors");

        groupService.grantPermission(SU, group.id(), "USER", "CREATE");
        groupService.grantPermission(SU, group.id(), "AUDIT_LOG", "VIEW");

        assertThat(groupService.findByName("Editors")).map(GroupSummary::id).contains(group.id());
        assertThat(groupService.permissionsOf(group.id())).containsExactlyInAnyOrder("USER:CREATE", "AUDIT_LOG:VIEW");
    }

    @Test
    @DisplayName("OUT-13: revoked permission is no longer stored")
    void shouldRemovePermission_whenRevoked() {
        GroupSummary group = groupService.createGroup(SU, "Editors");
        groupService.grantPermission(SU, group.id(), "USER", "CREATE");
        groupService.grantPermission(SU, group.id(), "USER", "UPDATE");

        groupService.revokePermission(SU, group.id(), "USER", "CREATE");

        assertThat(groupService.permissionsOf(group.id())).containsExactly("USER:UPDATE");
    }

    @Test
    @DisplayName("OUT-13: group creation and permission changes are audited")
    void shouldAuditGroupAndPermissionChanges_whenPerformed() {
        GroupSummary group = groupService.createGroup(SU, "Editors");
        groupService.grantPermission(SU, group.id(), "USER", "CREATE");
        groupService.revokePermission(SU, group.id(), "USER", "CREATE");

        assertThat(auditService.findAll(SU))
                .extracting(r -> r.action())
                .contains("GROUP_CREATED", "PERMISSION_GRANTED", "PERMISSION_REVOKED");
    }

    @Test
    @DisplayName("OUT-16: user without permission cannot create a group")
    void shouldDenyCreateGroup_whenActorLacksPermission() {
        createUser("Plain User", "plain");

        assertThatThrownBy(() -> groupService.createGroup("plain", "Sneaky"))
                .isInstanceOf(AccessDeniedException.class);

        assertThat(groupService.findByName("Sneaky")).isEmpty();
    }

    @Test
    @DisplayName("OUT-16: user without permission cannot change group permissions")
    void shouldDenyGrantAndRevoke_whenActorLacksPermission() {
        GroupSummary group = groupService.createGroup(SU, "Editors");
        groupService.grantPermission(SU, group.id(), "USER", "UPDATE");
        createUser("Plain User", "plain");

        assertThatThrownBy(() -> groupService.grantPermission("plain", group.id(), "USER", "DELETE"))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> groupService.revokePermission("plain", group.id(), "USER", "UPDATE"))
                .isInstanceOf(AccessDeniedException.class);

        assertThat(groupService.permissionsOf(group.id())).containsExactly("USER:UPDATE");
    }

    @Test
    @DisplayName("OUT-16: user with USER_GROUP:CREATE can create groups")
    void shouldAllowCreateGroup_whenActorHasPermission() {
        createUserWithPermission("groupadmin", "USER_GROUP", "CREATE");

        GroupSummary group = groupService.createGroup("groupadmin", "Reviewers");

        assertThat(group.name()).isEqualTo("Reviewers");
    }

    @Test
    @DisplayName("OUT-17: deleting a group moves its members to Default View Only and audits it")
    void shouldMoveMembersToDefaultGroup_whenGroupDeleted() {
        GroupSummary fallback = groupService.createGroup(SU, DEFAULT_GROUP);
        GroupSummary group = groupService.createGroup(SU, "Editors");
        UserSummary member = createUser("Member", "member");
        groupService.addUser(SU, group.id(), member.id());

        groupService.deleteGroup(SU, group.id());

        assertThat(groupService.findByName("Editors")).isEmpty();
        assertThat(groupService.memberIds(fallback.id())).containsExactly(member.id());
        assertThat(userService.searchUsers("member")).extracting(UserSummary::active).containsExactly(true);
        assertThat(auditService.findAll(SU)).extracting(r -> r.action()).contains("GROUP_DELETED");
    }

    @Test
    @DisplayName("OUT-18: deleting a group with members and no fallback is rejected with guidance")
    void shouldRejectDelete_whenMembersExistAndNoDefaultGroup() {
        GroupSummary group = groupService.createGroup(SU, "Editors");
        UserSummary member = createUser("Member", "member");
        groupService.addUser(SU, group.id(), member.id());

        assertThatThrownBy(() -> groupService.deleteGroup(SU, group.id()))
                .isInstanceOf(GroupHasMembersException.class)
                .message().containsIgnoringCase("move");

        assertThat(groupService.findByName("Editors")).isPresent();
        assertThat(groupService.memberIds(group.id())).containsExactly(member.id());
    }

    @Test
    @DisplayName("OUT-19: empty group is deleted even when no fallback group exists")
    void shouldDeleteEmptyGroup_whenNoDefaultGroup() {
        GroupSummary group = groupService.createGroup(SU, "Empty");

        groupService.deleteGroup(SU, group.id());

        assertThat(groupService.findByName("Empty")).isEmpty();
    }

    @Test
    @DisplayName("OUT-28: membership changes are audited")
    void shouldAuditMembershipChanges_whenUserAddedAndRemoved() {
        GroupSummary group = groupService.createGroup(SU, "Editors");
        UserSummary member = createUser("Member", "member");

        groupService.addUser(SU, group.id(), member.id());
        groupService.removeUser(SU, group.id(), member.id());

        assertThat(groupService.memberIds(group.id())).isEmpty();
        assertThat(auditService.findAll(SU))
                .extracting(r -> r.action())
                .contains("GROUP_MEMBER_ADDED", "GROUP_MEMBER_REMOVED");
    }

    @Test
    @DisplayName("OUT-20: deactivating a user keeps group membership")
    void shouldKeepMembership_whenUserDeactivated() {
        GroupSummary group = groupService.createGroup(SU, "Editors");
        UserSummary member = createUser("Member", "member");
        groupService.addUser(SU, group.id(), member.id());

        userService.deactivateUser(SU, member.id());

        assertThat(groupService.memberIds(group.id())).containsExactly(member.id());
    }
}
