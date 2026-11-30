package org.codekraken.doc4ai.workspace;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Set;

import org.codekraken.doc4ai.Phase2TestSupport;
import org.codekraken.doc4ai.docgroup.dto.DocGroupDto;
import org.codekraken.doc4ai.document.dto.CreateDocumentRequest;
import org.codekraken.doc4ai.doctype.dto.DocumentTypeDto;
import org.codekraken.doc4ai.group.dto.GroupSummary;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.user.dto.UserSummary;
import org.codekraken.doc4ai.workspace.domain.PublishingMode;
import org.codekraken.doc4ai.workspace.dto.WorkspaceDto;
import org.codekraken.doc4ai.workspace.dto.WorkspaceMember;
import org.codekraken.doc4ai.workspace.dto.WorkspaceRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

/** Workspace membership: only members (and the Super User) reach a workspace; groups still decide the actions. */
class WorkspaceMembershipTests extends Phase2TestSupport {

    private WorkspaceDto ws;
    private DocGroupDto docGroup;

    @BeforeEach
    void setUp() {
        ws = workspaceService.createWorkspace(SU, new WorkspaceRequest("Members only", "d", PublishingMode.DIRECT));
        docGroup = docGroup(ws.id(), "Inner", null);
    }

    @Test
    @DisplayName("a non-member with a global WORKSPACE:VIEW grant cannot reach the workspace or its doc groups")
    void shouldDenyNonMember_evenWithGlobalGrant() {
        userWithGlobalGrants("bob", "WORKSPACE:VIEW", "DOC_GROUP:VIEW");

        assertThatThrownBy(() -> workspaceService.getWorkspace("bob", ws.id()))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> docGroupService.getDocGroup("bob", docGroup.id()))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(workspaceService.listWorkspaces("bob")).extracting(WorkspaceDto::id).doesNotContain(ws.id());
    }

    @Test
    @DisplayName("adding a member grants access; removing the member takes it away again")
    void shouldFollowMembership_whenAddedAndRemoved() {
        UserSummary bob = userWithGlobalGrants("bob", "WORKSPACE:VIEW", "DOC_GROUP:VIEW");

        workspaceService.addMember(SU, ws.id(), bob.id());

        assertThat(workspaceService.getWorkspace("bob", ws.id()).name()).isEqualTo("Members only");
        assertThat(docGroupService.getDocGroup("bob", docGroup.id()).name()).isEqualTo("Inner");
        assertThat(workspaceService.listWorkspaces("bob")).extracting(WorkspaceDto::id).contains(ws.id());

        workspaceService.removeMember(SU, ws.id(), bob.id());

        assertThatThrownBy(() -> workspaceService.getWorkspace("bob", ws.id()))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("membership alone does not grant actions; the user's groups still decide")
    void shouldNotGrantActions_fromMembershipAlone() {
        DocumentTypeDto type = docType();
        UserSummary bob = userWithGlobalGrants("bob", "WORKSPACE:VIEW");
        workspaceService.addMember(SU, ws.id(), bob.id());

        assertThatThrownBy(() -> documentService.createDocument("bob",
                new CreateDocumentRequest("Doc", type.id(), ORIGINAL, Set.of(), inWorkspace(ws.id()))))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("the creator becomes a member and can always view the workspace")
    void shouldMakeCreatorMember_withViewRight() {
        userWithGlobalGrants("carol", "WORKSPACE:CREATE");

        WorkspaceDto own = workspaceService.createWorkspace("carol",
                new WorkspaceRequest("Carol's", "d", PublishingMode.DIRECT));

        assertThat(workspaceService.getWorkspace("carol", own.id()).name()).isEqualTo("Carol's");
        List<WorkspaceMember> members = workspaceService.listMembers("carol", own.id());
        assertThat(members).extracting(WorkspaceMember::username).containsExactly("carol");
        assertThat(members.getFirst().creator()).isTrue();
    }

    @Test
    @DisplayName("only a member holding WORKSPACE:UPDATE (or the Super User) can add or remove members")
    void shouldRestrictMemberManagement_toWorkspaceUpdaters() {
        UserSummary viewer = userWithGlobalGrants("viewer", "WORKSPACE:VIEW");
        UserSummary editor = userWithGlobalGrants("editor", "WORKSPACE:VIEW", "WORKSPACE:UPDATE");
        UserSummary dave = createUser("Dave", "dave");
        workspaceService.addMember(SU, ws.id(), viewer.id());

        assertThatThrownBy(() -> workspaceService.addMember("viewer", ws.id(), dave.id()))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> workspaceService.addMember("editor", ws.id(), dave.id()))
                .isInstanceOf(AccessDeniedException.class);

        workspaceService.addMember(SU, ws.id(), editor.id());
        workspaceService.addMember("editor", ws.id(), dave.id());
        workspaceService.removeMember("editor", ws.id(), viewer.id());

        assertThat(workspaceService.listMembers(SU, ws.id())).extracting(WorkspaceMember::username)
                .containsExactly("dave", "editor", SU);
    }

    @Test
    @DisplayName("the Super User reaches every workspace without being a member")
    void shouldLetSuperUserSeeAllWorkspaces() {
        userWithGlobalGrants("carol", "WORKSPACE:CREATE");
        WorkspaceDto own = workspaceService.createWorkspace("carol",
                new WorkspaceRequest("Carol's", "d", PublishingMode.DIRECT));

        assertThat(workspaceService.listMembers(SU, own.id())).extracting(WorkspaceMember::username)
                .containsExactly("carol");
        assertThat(workspaceService.listWorkspaces(SU)).extracting(WorkspaceDto::id).contains(ws.id(), own.id());
        assertThat(workspaceService.getWorkspace(SU, own.id()).name()).isEqualTo("Carol's");
    }

    @Test
    @DisplayName("deleting a user removes their workspace membership")
    void shouldRemoveMembership_whenUserDeleted() {
        UserSummary bob = createUser("Bob", "bob");
        workspaceService.addMember(SU, ws.id(), bob.id());

        userService.deleteUser(SU, bob.id());
        entityManager.flush();
        entityManager.clear();

        assertThat(workspaceService.listMembers(SU, ws.id())).extracting(WorkspaceMember::username)
                .containsExactly(SU);
    }

    /** Creates a user in a fresh group holding the given global grants, without joining any workspace. */
    private UserSummary userWithGlobalGrants(String username, String... permissions) {
        UserSummary user = createUser("Name of " + username, username);
        GroupSummary group = groupService.createGroup(SU, "Grants of " + username);
        groupService.addUser(SU, group.id(), user.id());
        for (String permission : permissions) {
            String[] parts = permission.split(":");
            groupService.grantPermission(SU, group.id(), Scope.global(), parts[0], parts[1]);
        }
        return user;
    }
}
