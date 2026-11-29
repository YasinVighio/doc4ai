package org.codekraken.doc4ai.workspace;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.Method;
import java.util.Arrays;

import org.codekraken.doc4ai.Phase2TestSupport;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.workspace.domain.PublishingMode;
import org.codekraken.doc4ai.workspace.dto.WorkspaceDto;
import org.codekraken.doc4ai.workspace.dto.WorkspaceRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

class WorkspaceServiceTests extends Phase2TestSupport {

    @Test
    @DisplayName("P2-3: user with WORKSPACE:CREATE creates a workspace with its publishing mode")
    void shouldCreateWorkspace_whenUserMayCreate() {
        allow("creator", Scope.global(), "WORKSPACE", "CREATE");

        WorkspaceDto created = workspaceService.createWorkspace("creator",
                new WorkspaceRequest("Engineering", "Eng docs", PublishingMode.APPROVAL));

        assertThat(created.name()).isEqualTo("Engineering");
        assertThat(created.description()).isEqualTo("Eng docs");
        assertThat(created.publishingMode()).isEqualTo(PublishingMode.APPROVAL);
    }

    @Test
    @DisplayName("P2-3: creating a workspace without permission is denied")
    void shouldDenyCreate_whenUserLacksPermission() {
        allow("viewer", Scope.global(), "WORKSPACE", "VIEW");

        assertThatThrownBy(() -> workspaceService.createWorkspace("viewer",
                new WorkspaceRequest("Nope", "x", PublishingMode.DIRECT)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("P2-3: updating changes name, description and publishing mode")
    void shouldUpdateWorkspace_whenUserMayUpdate() {
        WorkspaceDto ws = workspace(PublishingMode.DIRECT);
        allow("editor", Scope.workspace(ws.id()), "WORKSPACE", "UPDATE", "VIEW");

        WorkspaceDto updated = workspaceService.updateWorkspace("editor", ws.id(),
                new WorkspaceRequest("Renamed", "New desc", PublishingMode.APPROVAL));

        assertThat(updated.name()).isEqualTo("Renamed");
        assertThat(workspaceService.getWorkspace("editor", ws.id()).publishingMode())
                .isEqualTo(PublishingMode.APPROVAL);
    }

    @Test
    @DisplayName("P2-3: update without WORKSPACE:UPDATE in that workspace is denied and changes nothing")
    void shouldDenyUpdate_whenPermissionIsForAnotherWorkspace() {
        WorkspaceDto target = workspace(PublishingMode.DIRECT);
        WorkspaceDto other = workspace(PublishingMode.DIRECT);
        allow("editor", Scope.workspace(other.id()), "WORKSPACE", "UPDATE");

        assertThatThrownBy(() -> workspaceService.updateWorkspace("editor", target.id(),
                new WorkspaceRequest("Hacked", "x", PublishingMode.APPROVAL)))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(workspaceService.getWorkspace(SU, target.id()).name()).isEqualTo("Workspace DIRECT");
    }

    @Test
    @DisplayName("P2-3: view needs WORKSPACE:VIEW")
    void shouldDenyView_whenUserLacksViewPermission() {
        WorkspaceDto ws = workspace(PublishingMode.DIRECT);
        allow("nobody", Scope.global(), "DOCUMENT_TYPE", "VIEW");

        assertThatThrownBy(() -> workspaceService.getWorkspace("nobody", ws.id()))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("P2-3: list returns only the workspaces the user may view")
    void shouldListOnlyViewableWorkspaces() {
        WorkspaceDto visible = workspace(PublishingMode.DIRECT);
        workspace(PublishingMode.APPROVAL);
        allow("reader", Scope.workspace(visible.id()), "WORKSPACE", "VIEW");

        assertThat(workspaceService.listWorkspaces("reader")).extracting(WorkspaceDto::id)
                .containsExactly(visible.id());
    }

    @Test
    @DisplayName("P2-4: no workspace delete operation exists")
    void shouldOfferNoDeleteOperation() {
        assertThat(Arrays.stream(WorkspaceService.class.getMethods()).map(Method::getName))
                .noneMatch(name -> name.toLowerCase().contains("delete"));
    }
}
