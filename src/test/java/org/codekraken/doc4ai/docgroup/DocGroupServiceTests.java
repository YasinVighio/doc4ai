package org.codekraken.doc4ai.docgroup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.codekraken.doc4ai.Phase2TestSupport;
import org.codekraken.doc4ai.docgroup.dto.DocGroupDto;
import org.codekraken.doc4ai.docgroup.dto.DocGroupRequest;
import org.codekraken.doc4ai.docgroup.exception.DocGroupNotEmptyException;
import org.codekraken.doc4ai.doctype.dto.DocumentTypeDto;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.workspace.domain.PublishingMode;
import org.codekraken.doc4ai.workspace.dto.WorkspaceDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

class DocGroupServiceTests extends Phase2TestSupport {

    @Test
    @DisplayName("P2-5: doc group without own mode inherits the workspace publishing mode")
    void shouldInheritMode_whenGroupHasNoOwnMode() {
        WorkspaceDto ws = workspace(PublishingMode.APPROVAL);
        allow("lead", Scope.workspace(ws.id()), "DOC_GROUP", "CREATE");

        DocGroupDto group = docGroupService.createDocGroup("lead", ws.id(),
                new DocGroupRequest("Backend", "BE docs", null));

        assertThat(group.workspaceId()).isEqualTo(ws.id());
        assertThat(group.publishingMode()).isNull();
        assertThat(group.effectivePublishingMode()).isEqualTo(PublishingMode.APPROVAL);
    }

    @Test
    @DisplayName("P2-5: doc group's own mode overrides the workspace mode")
    void shouldOverrideMode_whenGroupHasOwnMode() {
        WorkspaceDto ws = workspace(PublishingMode.APPROVAL);

        DocGroupDto group = docGroup(ws.id(), "Fast lane", PublishingMode.DIRECT);

        assertThat(group.effectivePublishingMode()).isEqualTo(PublishingMode.DIRECT);
    }

    @Test
    @DisplayName("P2-5: creating a doc group without DOC_GROUP:CREATE in the workspace is denied")
    void shouldDenyCreate_whenNoPermissionInWorkspace() {
        WorkspaceDto ws = workspace(PublishingMode.DIRECT);
        WorkspaceDto other = workspace(PublishingMode.DIRECT);
        allow("lead", Scope.workspace(other.id()), "DOC_GROUP", "CREATE");

        assertThatThrownBy(() -> docGroupService.createDocGroup("lead", ws.id(),
                new DocGroupRequest("Nope", "x", null))).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("P2-5: update changes name and publishing mode, effective mode follows")
    void shouldUpdateDocGroup_whenUserMayUpdate() {
        WorkspaceDto ws = workspace(PublishingMode.DIRECT);
        DocGroupDto group = docGroup(ws.id(), "Old", null);
        allow("lead", Scope.docGroup(group.id()), "DOC_GROUP", "UPDATE", "VIEW");

        DocGroupDto updated = docGroupService.updateDocGroup("lead", group.id(),
                new DocGroupRequest("New", "d", PublishingMode.APPROVAL));

        assertThat(updated.name()).isEqualTo("New");
        assertThat(docGroupService.getDocGroup("lead", group.id()).effectivePublishingMode())
                .isEqualTo(PublishingMode.APPROVAL);
    }

    @Test
    @DisplayName("P2-5: list returns the doc groups of the workspace the user may view")
    void shouldListViewableDocGroupsOfWorkspace() {
        WorkspaceDto ws = workspace(PublishingMode.DIRECT);
        WorkspaceDto other = workspace(PublishingMode.DIRECT);
        docGroup(ws.id(), "A", null);
        docGroup(ws.id(), "B", null);
        docGroup(other.id(), "C", null);
        allow("reader", Scope.workspace(ws.id()), "DOC_GROUP", "VIEW");

        assertThat(docGroupService.listDocGroups("reader", ws.id())).extracting(DocGroupDto::name)
                .containsExactlyInAnyOrder("A", "B");
    }

    @Test
    @DisplayName("P2-6: deleting a doc group that holds documents is refused and the group remains")
    void shouldRefuseDelete_whenGroupHoldsDocuments() {
        WorkspaceDto ws = workspace(PublishingMode.DIRECT);
        DocGroupDto group = docGroup(ws.id(), "Busy", null);
        DocumentTypeDto type = docType();
        createDoc(SU, type.id(), inDocGroup(group.id()), "Doc");

        assertThatThrownBy(() -> docGroupService.deleteDocGroup(SU, group.id()))
                .isInstanceOf(DocGroupNotEmptyException.class);
        assertThat(docGroupService.getDocGroup(SU, group.id()).name()).isEqualTo("Busy");
    }

    @Test
    @DisplayName("P2-6: deleting an empty doc group succeeds")
    void shouldDeleteDocGroup_whenEmpty() {
        WorkspaceDto ws = workspace(PublishingMode.DIRECT);
        DocGroupDto group = docGroup(ws.id(), "Empty", null);
        allow("lead", Scope.docGroup(group.id()), "DOC_GROUP", "DELETE");

        docGroupService.deleteDocGroup("lead", group.id());

        assertThat(docGroupService.listDocGroups(SU, ws.id())).isEmpty();
    }

    @Test
    @DisplayName("P2-6: deleting an empty doc group without DOC_GROUP:DELETE is denied")
    void shouldDenyDelete_whenUserLacksPermission() {
        WorkspaceDto ws = workspace(PublishingMode.DIRECT);
        DocGroupDto group = docGroup(ws.id(), "Empty", null);
        allow("lead", Scope.docGroup(group.id()), "DOC_GROUP", "UPDATE");

        assertThatThrownBy(() -> docGroupService.deleteDocGroup("lead", group.id()))
                .isInstanceOf(AccessDeniedException.class);
    }
}
