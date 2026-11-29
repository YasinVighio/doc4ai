package org.codekraken.doc4ai.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.codekraken.doc4ai.Phase2TestSupport;
import org.codekraken.doc4ai.docgroup.dto.DocGroupDto;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.workspace.domain.PublishingMode;
import org.codekraken.doc4ai.workspace.dto.WorkspaceDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ScopedPermissionTests extends Phase2TestSupport {

    @Test
    @DisplayName("P2-2: workspace-scope grant allows that workspace only")
    void shouldAllowOnlyGrantedWorkspace_whenGrantIsWorkspaceScoped() {
        WorkspaceDto first = workspace(PublishingMode.DIRECT);
        WorkspaceDto second = workspace(PublishingMode.DIRECT);
        allow("alice", Scope.workspace(first.id()), "DOCUMENT", "VIEW");

        assertThat(permissionService.isAllowed("alice", "DOCUMENT", "VIEW", Scope.workspace(first.id()))).isTrue();
        assertThat(permissionService.isAllowed("alice", "DOCUMENT", "VIEW", Scope.workspace(second.id()))).isFalse();
    }

    @Test
    @DisplayName("P2-2: global grant applies when no narrower grants exist")
    void shouldAllowAtWorkspace_whenOnlyGlobalGrantExists() {
        WorkspaceDto ws = workspace(PublishingMode.DIRECT);
        allow("alice", Scope.global(), "DOCUMENT", "VIEW");

        assertThat(permissionService.isAllowed("alice", "DOCUMENT", "VIEW", Scope.workspace(ws.id()))).isTrue();
    }

    @Test
    @DisplayName("P2-2: workspace grant is inherited by its doc groups when the group has no grants")
    void shouldAllowAtDocGroup_whenOnlyWorkspaceGrantExists() {
        WorkspaceDto ws = workspace(PublishingMode.DIRECT);
        DocGroupDto group = docGroup(ws.id(), "Team", null);
        allow("alice", Scope.workspace(ws.id()), "DOCUMENT", "VIEW");

        assertThat(permissionService.isAllowed("alice", "DOCUMENT", "VIEW", Scope.docGroup(group.id()))).isTrue();
    }

    @Test
    @DisplayName("P2-2: doc group grants override workspace grants (denying what the workspace allows)")
    void shouldDeny_whenDocGroupGrantsExistWithoutThePermissionAndWorkspaceAllows() {
        WorkspaceDto ws = workspace(PublishingMode.DIRECT);
        DocGroupDto group = docGroup(ws.id(), "Team", null);
        allow("alice", Scope.workspace(ws.id()), "DOCUMENT", "VIEW");
        allow("alice", Scope.docGroup(group.id()), "DOCUMENT", "CREATE");

        assertThat(permissionService.isAllowed("alice", "DOCUMENT", "VIEW", Scope.docGroup(group.id()))).isFalse();
        assertThat(permissionService.isAllowed("alice", "DOCUMENT", "CREATE", Scope.docGroup(group.id()))).isTrue();
    }

    @Test
    @DisplayName("P2-2: doc group grants override workspace grants (allowing what the workspace denies)")
    void shouldAllow_whenDocGroupGrantsPermissionAndWorkspaceDoesNot() {
        WorkspaceDto ws = workspace(PublishingMode.DIRECT);
        DocGroupDto group = docGroup(ws.id(), "Team", null);
        allow("alice", Scope.workspace(ws.id()), "DOCUMENT", "CREATE");
        allow("alice", Scope.docGroup(group.id()), "DOCUMENT", "VIEW");

        assertThat(permissionService.isAllowed("alice", "DOCUMENT", "VIEW", Scope.docGroup(group.id()))).isTrue();
        assertThat(permissionService.isAllowed("alice", "DOCUMENT", "VIEW", Scope.workspace(ws.id()))).isFalse();
    }

    @Test
    @DisplayName("P2-2: no grants anywhere means denied")
    void shouldDeny_whenNothingIsGranted() {
        WorkspaceDto ws = workspace(PublishingMode.DIRECT);
        allow("alice", Scope.global(), "DOCUMENT_TYPE", "VIEW");

        assertThat(permissionService.isAllowed("alice", "DOCUMENT", "VIEW", Scope.workspace(ws.id()))).isFalse();
    }

    @Test
    @DisplayName("P2-2: Super User is allowed in every scope")
    void shouldAllowSuperUser_whenAnyScope() {
        WorkspaceDto ws = workspace(PublishingMode.APPROVAL);
        DocGroupDto group = docGroup(ws.id(), "Team", null);

        assertThat(permissionService.isAllowed(SU, "DOCUMENT", "APPROVE", Scope.docGroup(group.id()))).isTrue();
        assertThat(permissionService.isAllowed(SU, "WORKSPACE", "CREATE", Scope.global())).isTrue();
    }

    @Test
    @DisplayName("P2-2: revoking a scoped grant removes the permission")
    void shouldDeny_whenScopedGrantIsRevoked() {
        WorkspaceDto ws = workspace(PublishingMode.DIRECT);
        allow("alice", Scope.workspace(ws.id()), "DOCUMENT", "VIEW");

        groupService.revokePermission(SU, groupIdOf("alice"), Scope.workspace(ws.id()), "DOCUMENT", "VIEW");

        assertThat(permissionService.isAllowed("alice", "DOCUMENT", "VIEW", Scope.workspace(ws.id()))).isFalse();
    }
}
