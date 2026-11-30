package org.codekraken.doc4ai.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Set;

import org.codekraken.doc4ai.document.dto.CreateDocumentRequest;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.doctype.dto.DocumentTypeDto;
import org.codekraken.doc4ai.group.dto.GroupSummary;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.user.dto.UserSummary;
import org.codekraken.doc4ai.workspace.domain.PublishingMode;
import org.codekraken.doc4ai.workspace.dto.WorkspaceDto;
import org.codekraken.doc4ai.workspace.dto.WorkspaceMember;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Workspace members on the web, rights-aware buttons, and the reworked groups page. */
class WorkspaceMembersAndRightsPagesTests extends WebTestSupport {

    private WorkspaceDto ws;
    private DocumentTypeDto type;

    @BeforeEach
    void setUp() {
        type = docType();
        ws = workspace(PublishingMode.DIRECT);
        allow("viewer", Scope.workspace(ws.id()), "WORKSPACE", "VIEW");
        allow("viewer", Scope.workspace(ws.id()), "DOCUMENT", "VIEW");
        allow("viewer", Scope.global(), "DOCUMENT_TYPE", "VIEW");
    }

    @Test
    @DisplayName("a view-only member sees the members but no Edit, New doc group, Add member or Remove buttons")
    void shouldHideWorkspaceActions_forViewOnlyMember() throws Exception {
        String body = html("/workspaces/" + ws.id(), asUser("viewer"));

        assertThat(body).contains("viewer").doesNotContain("/workspaces/" + ws.id() + "/edit")
                .doesNotContain("New doc group").doesNotContain("Add member").doesNotContain(">Remove<");
    }

    @Test
    @DisplayName("the Super User sees every workspace action, including member management")
    void shouldShowWorkspaceActions_forSuperUser() throws Exception {
        String body = html("/workspaces/" + ws.id(), asSuperUser());

        assertThat(body).contains("/workspaces/" + ws.id() + "/edit").contains("New doc group")
                .contains("Add member").contains(">Remove<");
    }

    @Test
    @DisplayName("posting the add-member form makes the user a member; the remove form takes them out")
    void shouldAddAndRemoveMember_throughPages() throws Exception {
        UserSummary dave = createUser("Dave", "dave");

        submit("/workspaces/" + ws.id() + "/members", "userId", String.valueOf(dave.id()));
        assertThat(memberNames()).contains("dave");

        submit("/workspaces/" + ws.id() + "/members/" + dave.id() + "/delete");
        assertThat(memberNames()).doesNotContain("dave");
    }

    @Test
    @DisplayName("a view-only member cannot add members by posting the form directly")
    void shouldRefuseAddMember_forViewOnlyMember() throws Exception {
        UserSummary dave = createUser("Dave", "dave");

        mvc.perform(post("/workspaces/" + ws.id() + "/members").with(asUser("viewer")).with(csrf())
                .param("userId", String.valueOf(dave.id()))).andExpect(status().isForbidden());

        assertThat(memberNames()).doesNotContain("dave");
    }

    @Test
    @DisplayName("the REST API lists, adds and removes workspace members")
    void shouldManageMembers_throughApi() throws Exception {
        UserSummary dave = createUser("Dave", "dave");

        mvc.perform(post("/api/workspaces/" + ws.id() + "/members").with(asSuperUser()).with(csrf())
                .contentType(JSON).content("{\"userId\":" + dave.id() + "}")).andExpect(status().isNoContent());
        String listed = mvc.perform(get("/api/workspaces/" + ws.id() + "/members").with(asSuperUser()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(listed).contains("\"username\":\"dave\"");

        mvc.perform(delete("/api/workspaces/" + ws.id() + "/members/" + dave.id()).with(asSuperUser()).with(csrf()))
                .andExpect(status().isNoContent());
        assertThat(memberNames()).doesNotContain("dave");
    }

    @Test
    @DisplayName("a viewer of a document sees no Edit, Approve or Reject buttons; the Super User does")
    void shouldHideDocumentActions_withoutRights() throws Exception {
        DocumentDto doc = documentService.createDocument(SU,
                new CreateDocumentRequest("Guarded", type.id(), ORIGINAL, Set.of(), inWorkspace(ws.id())));

        assertThat(html("/documents/" + doc.id(), asUser("viewer"))).contains("Guarded")
                .doesNotContain("/documents/" + doc.id() + "/edit").doesNotContain("/move");
        assertThat(html("/documents/" + doc.id(), asSuperUser())).contains("/documents/" + doc.id() + "/edit");
    }

    @Test
    @DisplayName("the document types page hides Create, Save and Delete without the matching rights")
    void shouldHideTypeActions_withoutRights() throws Exception {
        assertThat(html("/document-types", asUser("viewer"))).contains("Guide")
                .doesNotContain(">Create<").doesNotContain(">Save<").doesNotContain(">Delete<");
        assertThat(html("/document-types", asSuperUser()))
                .contains(">Create<").contains(">Save<").contains(">Delete<");
    }

    @Test
    @DisplayName("the groups page shows members and assigned permissions in separate sections")
    void shouldShowGroupMembersAndPermissionsSeparately() throws Exception {
        GroupSummary group = groupService.createGroup(SU, "Reviewers Guild");
        UserSummary erin = createUser("Erin", "erin");
        groupService.addUser(SU, group.id(), erin.id());
        groupService.grantPermission(SU, group.id(), Scope.global(), "DOCUMENT", "APPROVE");
        groupService.grantPermission(SU, group.id(), Scope.workspace(ws.id()), "DOCUMENT", "REJECT");

        String body = html("/admin/groups", asSuperUser());

        assertThat(body).contains("Reviewers Guild").contains("Members").contains("Assigned permissions")
                .contains("erin").contains("APPROVE").contains("REJECT in WORKSPACE " + ws.id())
                .contains("/admin/groups/" + group.id() + "/members/" + erin.id() + "/delete");
    }

    @Test
    @DisplayName("removing a user from a group on the groups page takes them out of the group")
    void shouldRemoveGroupMember_throughGroupsPage() throws Exception {
        GroupSummary group = groupService.createGroup(SU, "Reviewers Guild");
        UserSummary erin = createUser("Erin", "erin");
        groupService.addUser(SU, group.id(), erin.id());

        submit("/admin/groups/" + group.id() + "/members/" + erin.id() + "/delete");

        assertThat(groupService.memberIds(group.id())).doesNotContain(erin.id());
    }

    private String html(String path, RequestPostProcessor user) throws Exception {
        return mvc.perform(get(path).with(user)).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString();
    }

    private void submit(String path, String... nameValuePairs) throws Exception {
        var request = post(path).with(asSuperUser()).with(csrf());
        for (int i = 0; i < nameValuePairs.length; i += 2) {
            request = request.param(nameValuePairs[i], nameValuePairs[i + 1]);
        }
        mvc.perform(request).andExpect(status().is3xxRedirection());
    }

    private List<String> memberNames() {
        return workspaceService.listMembers(SU, ws.id()).stream().map(WorkspaceMember::username).toList();
    }
}
