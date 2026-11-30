package org.codekraken.doc4ai.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Set;

import org.codekraken.doc4ai.changerequest.domain.ChangeRequestStatus;
import org.codekraken.doc4ai.changerequest.domain.RecipientType;
import org.codekraken.doc4ai.changerequest.dto.ChangeRequestDto;
import org.codekraken.doc4ai.changerequest.dto.SubmitChangeRequest;
import org.codekraken.doc4ai.docgroup.dto.DocGroupDto;
import org.codekraken.doc4ai.document.domain.DocumentStatus;
import org.codekraken.doc4ai.document.domain.RejectionDisposition;
import org.codekraken.doc4ai.document.dto.CreateDocumentRequest;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.document.dto.UpdateDocumentRequest;
import org.codekraken.doc4ai.doctype.dto.DocumentTypeDto;
import org.codekraken.doc4ai.doctype.dto.DocumentTypeRequest;
import org.codekraken.doc4ai.privategroup.dto.PrivateGroupDto;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.settings.SettingsService;
import org.codekraken.doc4ai.settings.dto.AppSettingsDto;
import org.codekraken.doc4ai.workspace.domain.PublishingMode;
import org.codekraken.doc4ai.workspace.dto.WorkspaceDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** P5-1 to P5-14: Thymeleaf screens for managing workspaces, doc groups, types, documents and private groups. */
class ManagementPagesTests extends WebTestSupport {

    @Autowired
    private SettingsService settingsService;

    private DocumentTypeDto type;
    private WorkspaceDto ws;

    @BeforeEach
    void setUp() {
        type = docType();
        ws = workspace(PublishingMode.DIRECT);
        allow("alice", Scope.workspace(ws.id()), "DOCUMENT", "CREATE", "UPDATE", "VIEW");
        allow("alice", Scope.workspace(ws.id()), "WORKSPACE", "VIEW");
    }

    private String html(String path, RequestPostProcessor user) throws Exception {
        return mvc.perform(get(path).with(user)).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString();
    }

    private String html(String path) throws Exception {
        return html(path, asUser("alice"));
    }

    /** Performs a POST with CSRF as the user and expects a redirect. */
    private MvcResult submit(String path, RequestPostProcessor user, String... nameValuePairs) throws Exception {
        var request = post(path).with(user).with(csrf());
        for (int i = 0; i < nameValuePairs.length; i += 2) {
            request = request.param(nameValuePairs[i], nameValuePairs[i + 1]);
        }
        return mvc.perform(request).andExpect(status().is3xxRedirection()).andReturn();
    }

    /** Loads the page a POST redirected to, carrying the flash message, and returns its HTML. */
    private String followRedirect(MvcResult result, RequestPostProcessor user) throws Exception {
        return mvc.perform(get(result.getResponse().getRedirectedUrl()).flashAttrs(result.getFlashMap()).with(user))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private DocumentDto docWithTags(String actor, String title, long workspaceId, String... tags) {
        return documentService.createDocument(actor,
                new CreateDocumentRequest(title, type.id(), ORIGINAL, Set.of(tags), inWorkspace(workspaceId)));
    }

    // ---------------------------------------------------------------- P5-1

    @Test
    @DisplayName("P5-1: the new-workspace form has name, description, publishingMode and a CSRF token")
    void shouldShowNewWorkspaceForm_toPermittedUser() throws Exception {
        allow("creator", Scope.global(), "WORKSPACE", "CREATE", "VIEW");

        String body = html("/workspaces/new", asUser("creator"));

        assertThat(body).contains("name=\"name\"").contains("name=\"description\"")
                .contains("name=\"publishingMode\"").contains("name=\"_csrf\"");
    }

    @Test
    @DisplayName("P5-1: posting the form creates the workspace with the chosen publishing mode")
    void shouldCreateWorkspace_whenPermittedUserPostsForm() throws Exception {
        allow("creator", Scope.global(), "WORKSPACE", "CREATE", "VIEW");

        submit("/workspaces", asUser("creator"), "name", "Engineering", "description", "Eng docs",
                "publishingMode", "APPROVAL");

        assertThat(workspaceService.listWorkspaces(SU)).filteredOn(w -> w.name().equals("Engineering"))
                .singleElement().satisfies(w -> {
                    assertThat(w.description()).isEqualTo("Eng docs");
                    assertThat(w.publishingMode()).isEqualTo(PublishingMode.APPROVAL);
                });
    }

    @Test
    @DisplayName("P5-1: the home page links to workspace creation for a permitted user")
    void shouldLinkToCreateWorkspace_onHomeForPermittedUser() throws Exception {
        allow("creator", Scope.global(), "WORKSPACE", "CREATE", "VIEW");

        assertThat(html("/", asUser("creator"))).contains("/workspaces/new");
    }

    @Test
    @DisplayName("P5-1: a user without WORKSPACE:CREATE gets 403 on the form and cannot create")
    void shouldForbidWorkspaceCreation_whenUserLacksPermission() throws Exception {
        mvc.perform(get("/workspaces/new").with(asUser("alice"))).andExpect(status().isForbidden());
        mvc.perform(post("/workspaces").with(asUser("alice")).with(csrf()).param("name", "Sneaky")
                .param("description", "d").param("publishingMode", "DIRECT")).andExpect(status().isForbidden());

        assertThat(workspaceService.listWorkspaces(SU)).extracting(WorkspaceDto::name).doesNotContain("Sneaky");
    }

    // ---------------------------------------------------------------- P5-2

    @Test
    @DisplayName("P5-2: editing a workspace changes name, description and publishing mode")
    void shouldUpdateWorkspace_whenUserMayUpdate() throws Exception {
        allow("editor", Scope.workspace(ws.id()), "WORKSPACE", "VIEW", "UPDATE");

        assertThat(html("/workspaces/" + ws.id() + "/edit", asUser("editor"))).contains(ws.name())
                .contains("name=\"publishingMode\"");
        submit("/workspaces/" + ws.id() + "/edit", asUser("editor"), "name", "Renamed", "description", "New text",
                "publishingMode", "APPROVAL");

        WorkspaceDto updated = workspaceService.getWorkspace(SU, ws.id());
        assertThat(updated.name()).isEqualTo("Renamed");
        assertThat(updated.description()).isEqualTo("New text");
        assertThat(updated.publishingMode()).isEqualTo(PublishingMode.APPROVAL);
    }

    @Test
    @DisplayName("P5-2: a user without WORKSPACE:UPDATE is denied and the workspace is unchanged")
    void shouldDenyWorkspaceEdit_whenUserLacksUpdate() throws Exception {
        mvc.perform(get("/workspaces/" + ws.id() + "/edit").with(asUser("alice")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/workspaces/" + ws.id() + "/edit").with(asUser("alice")).with(csrf())
                .param("name", "Hacked").param("description", "x").param("publishingMode", "APPROVAL"))
                .andExpect(status().isForbidden());

        WorkspaceDto unchanged = workspaceService.getWorkspace(SU, ws.id());
        assertThat(unchanged.name()).isEqualTo(ws.name());
        assertThat(unchanged.publishingMode()).isEqualTo(PublishingMode.DIRECT);
    }

    // ---------------------------------------------------------------- P5-3

    @Test
    @DisplayName("P5-3: creating a doc group with a publishing mode override stores the override")
    void shouldCreateDocGroup_withModeOverride() throws Exception {
        assertThat(html("/workspaces/" + ws.id() + "/doc-groups/new", asSuperUser()))
                .contains("name=\"name\"").contains("name=\"publishingMode\"");

        submit("/workspaces/" + ws.id() + "/doc-groups", asSuperUser(), "name", "Strict", "description", "d",
                "publishingMode", "APPROVAL");

        assertThat(docGroupService.listDocGroups(SU, ws.id())).singleElement().satisfies(g -> {
            assertThat(g.name()).isEqualTo("Strict");
            assertThat(g.publishingMode()).isEqualTo(PublishingMode.APPROVAL);
        });
    }

    @Test
    @DisplayName("P5-3: creating a doc group with an empty mode makes it inherit the workspace mode")
    void shouldCreateDocGroup_inheritingWorkspaceMode_whenModeEmpty() throws Exception {
        submit("/workspaces/" + ws.id() + "/doc-groups", asSuperUser(), "name", "Plain", "description", "d",
                "publishingMode", "");

        assertThat(docGroupService.listDocGroups(SU, ws.id())).singleElement().satisfies(g -> {
            assertThat(g.publishingMode()).isNull();
            assertThat(g.effectivePublishingMode()).isEqualTo(PublishingMode.DIRECT);
        });
    }

    @Test
    @DisplayName("P5-3: editing a doc group renames it and changes its override")
    void shouldUpdateDocGroup() throws Exception {
        DocGroupDto group = docGroup(ws.id(), "Old", null);

        assertThat(html("/doc-groups/" + group.id() + "/edit", asSuperUser())).contains("Old");
        submit("/doc-groups/" + group.id() + "/edit", asSuperUser(), "name", "New", "description", "d2",
                "publishingMode", "APPROVAL");

        DocGroupDto updated = docGroupService.getDocGroup(SU, group.id());
        assertThat(updated.name()).isEqualTo("New");
        assertThat(updated.publishingMode()).isEqualTo(PublishingMode.APPROVAL);
    }

    // ---------------------------------------------------------------- P5-4

    @Test
    @DisplayName("P5-4: deleting an empty doc group removes it")
    void shouldDeleteEmptyDocGroup() throws Exception {
        DocGroupDto group = docGroup(ws.id(), "Temp", null);

        submit("/doc-groups/" + group.id() + "/delete", asSuperUser());

        assertThat(docGroupService.listDocGroups(SU, ws.id())).isEmpty();
    }

    @Test
    @DisplayName("P5-4: deleting a non-empty doc group shows the error and the group stays")
    void shouldShowError_whenDeletingNonEmptyDocGroup() throws Exception {
        DocGroupDto group = docGroup(ws.id(), "Busy", null);
        createDoc(SU, type.id(), inDocGroup(group.id()), "Inside");

        MvcResult result = submit("/doc-groups/" + group.id() + "/delete", asSuperUser());

        assertThat(followRedirect(result, asSuperUser())).contains("still contains documents")
                .doesNotContain("Exception").doesNotContain("at org.codekraken");
        assertThat(docGroupService.listDocGroups(SU, ws.id())).extracting(DocGroupDto::id)
                .containsExactly(group.id());
    }

    // ---------------------------------------------------------------- P5-5

    @Test
    @DisplayName("P5-5: the document types page lists the types")
    void shouldListDocumentTypes() throws Exception {
        assertThat(html("/document-types", asSuperUser())).contains("Guide").contains("How-to guide");
    }

    @Test
    @DisplayName("P5-5: creating a document type through the form stores it")
    void shouldCreateDocumentType() throws Exception {
        submit("/document-types", asSuperUser(), "name", "Runbook", "description", "Ops procedures");

        assertThat(documentTypeService.listDocumentTypes(SU)).filteredOn(t -> t.name().equals("Runbook"))
                .singleElement().satisfies(t -> assertThat(t.description()).isEqualTo("Ops procedures"));
    }

    @Test
    @DisplayName("P5-5: editing a document type changes name and description")
    void shouldUpdateDocumentType() throws Exception {
        submit("/document-types/" + type.id(), asSuperUser(), "name", "Manual", "description", "Long form");

        DocumentTypeDto updated = documentTypeService.getDocumentType(SU, type.id());
        assertThat(updated.name()).isEqualTo("Manual");
        assertThat(updated.description()).isEqualTo("Long form");
    }

    @Test
    @DisplayName("P5-5: deleting an unused document type removes it")
    void shouldDeleteUnusedDocumentType() throws Exception {
        DocumentTypeDto unused = documentTypeService.createDocumentType(SU, new DocumentTypeRequest("Spare", "x"));

        submit("/document-types/" + unused.id() + "/delete", asSuperUser());

        assertThat(documentTypeService.listDocumentTypes(SU)).extracting(DocumentTypeDto::name)
                .doesNotContain("Spare");
    }

    @Test
    @DisplayName("P5-5: deleting a document type that is in use shows the error and keeps the type")
    void shouldShowError_whenDeletingTypeInUse() throws Exception {
        createDoc(SU, type.id(), inWorkspace(ws.id()), "Uses the type");

        MvcResult result = submit("/document-types/" + type.id() + "/delete", asSuperUser());

        assertThat(followRedirect(result, asSuperUser())).contains("is used by documents")
                .doesNotContain("at org.codekraken");
        assertThat(documentTypeService.listDocumentTypes(SU)).extracting(DocumentTypeDto::id).contains(type.id());
    }

    @Test
    @DisplayName("P5-5: a user without DOCUMENT_TYPE:VIEW gets 403 on the document types page")
    void shouldForbidDocumentTypesPage_whenUserLacksPermission() throws Exception {
        mvc.perform(get("/document-types").with(asUser("alice"))).andExpect(status().isForbidden());
    }

    // ---------------------------------------------------------------- P5-6

    @Test
    @DisplayName("P5-6: the document page offers a move form with destinationType and destinationId")
    void shouldOfferMoveForm_onDocumentPage() throws Exception {
        DocumentDto doc = createDoc(SU, type.id(), inWorkspace(ws.id()), "Movable");

        assertThat(html("/documents/" + doc.id(), asSuperUser())).contains("/documents/" + doc.id() + "/move")
                .contains("name=\"destinationType\"").contains("name=\"destinationId\"");
    }

    @Test
    @DisplayName("P5-6: posting the move form puts the document in the destination doc group")
    void shouldMoveDocument_toDocGroup() throws Exception {
        DocGroupDto group = docGroup(ws.id(), "Target", null);
        DocumentDto doc = createDoc(SU, type.id(), inWorkspace(ws.id()), "Movable");

        submit("/documents/" + doc.id() + "/move", asSuperUser(), "destinationType", "DOC_GROUP", "destinationId",
                String.valueOf(group.id()));

        assertThat(documentService.getDocument(SU, doc.id()).destination()).isEqualTo(inDocGroup(group.id()));
    }

    // ---------------------------------------------------------------- P5-7

    @Test
    @DisplayName("P5-7: sharing a private document into a direct workspace publishes it")
    void shouldShareDocument_andPublish_inDirectWorkspace() throws Exception {
        DocumentDto doc = createDoc("alice", type.id(), privateRoot(), "My draft");

        assertThat(html("/documents/" + doc.id())).contains("/documents/" + doc.id() + "/share");
        submit("/documents/" + doc.id() + "/share", asUser("alice"), "destinationType", "WORKSPACE",
                "destinationId", String.valueOf(ws.id()));

        DocumentDto shared = documentService.getDocument("alice", doc.id());
        assertThat(shared.status()).isEqualTo(DocumentStatus.PUBLISHED);
        assertThat(shared.destination()).isEqualTo(inWorkspace(ws.id()));
    }

    @Test
    @DisplayName("P5-7: sharing into an approval workspace leaves the document pending review")
    void shouldShareDocument_asPending_inApprovalWorkspace() throws Exception {
        WorkspaceDto approvalWs = workspace(PublishingMode.APPROVAL);
        allow("alice", Scope.workspace(approvalWs.id()), "DOCUMENT", "CREATE", "VIEW");
        DocumentDto doc = createDoc("alice", type.id(), privateRoot(), "Needs review");

        submit("/documents/" + doc.id() + "/share", asUser("alice"), "destinationType", "WORKSPACE",
                "destinationId", String.valueOf(approvalWs.id()));

        assertThat(documentService.getDocument("alice", doc.id()).status()).isEqualTo(DocumentStatus.PENDING_REVIEW);
    }

    @Test
    @DisplayName("P5-7: sharing to a destination the user may not create in shows an error and stays private")
    void shouldShowError_whenShareDenied() throws Exception {
        WorkspaceDto closedWs = workspace(PublishingMode.DIRECT);
        DocumentDto doc = createDoc("alice", type.id(), privateRoot(), "Stays mine");

        MvcResult result = submit("/documents/" + doc.id() + "/share", asUser("alice"), "destinationType",
                "WORKSPACE", "destinationId", String.valueOf(closedWs.id()));

        assertThat(followRedirect(result, asUser("alice"))).contains("alert").doesNotContain("at org.codekraken");
        assertThat(documentService.getDocument("alice", doc.id()).status()).isEqualTo(DocumentStatus.PRIVATE);
    }

    // ---------------------------------------------------------------- P5-8

    @Test
    @DisplayName("P5-8: creating a private group through the private page lists it for the owner only")
    void shouldCreatePrivateGroup() throws Exception {
        userWithoutGrants("bob");

        submit("/private-groups", asUser("alice"), "name", "Drafts");

        assertThat(privateGroupService.listPrivateGroups("alice")).extracting(PrivateGroupDto::name)
                .containsExactly("Drafts");
        assertThat(privateGroupService.listPrivateGroups("bob")).isEmpty();
        assertThat(html("/private")).contains("Drafts");
    }

    @Test
    @DisplayName("P5-8: renaming a private group changes its name")
    void shouldRenamePrivateGroup() throws Exception {
        PrivateGroupDto group = privateGroupService.createPrivateGroup("alice", "Drafts");

        submit("/private-groups/" + group.id(), asUser("alice"), "name", "Ideas");

        assertThat(privateGroupService.getPrivateGroup("alice", group.id()).name()).isEqualTo("Ideas");
    }

    @Test
    @DisplayName("P5-8: deleting a private group removes it")
    void shouldDeletePrivateGroup() throws Exception {
        PrivateGroupDto group = privateGroupService.createPrivateGroup("alice", "Drafts");

        submit("/private-groups/" + group.id() + "/delete", asUser("alice"));

        assertThat(privateGroupService.listPrivateGroups("alice")).isEmpty();
    }

    @Test
    @DisplayName("P5-8: sharing a private group into a workspace publishes its documents in a doc group")
    void shouldSharePrivateGroup_intoWorkspace() throws Exception {
        allow("alice", Scope.workspace(ws.id()), "DOC_GROUP", "CREATE", "VIEW");
        PrivateGroupDto group = privateGroupService.createPrivateGroup("alice", "Drafts");
        DocumentDto doc = createDoc("alice", type.id(), inPrivateGroup(group.id()), "Group member");

        submit("/private-groups/" + group.id() + "/share", asUser("alice"), "destinationType", "WORKSPACE",
                "destinationId", String.valueOf(ws.id()));

        DocumentDto shared = documentService.getDocument("alice", doc.id());
        assertThat(shared.status()).isEqualTo(DocumentStatus.PUBLISHED);
        assertThat(docGroupService.listDocGroups(SU, ws.id())).extracting(DocGroupDto::name)
                .containsExactly("Drafts");
        assertThat(privateGroupService.listPrivateGroups("alice")).isEmpty();
    }

    @Test
    @DisplayName("P5-8: sharing a private group into a doc group moves its documents there")
    void shouldSharePrivateGroup_intoDocGroup() throws Exception {
        DocGroupDto target = docGroup(ws.id(), "Target", null);
        allow("alice", Scope.docGroup(target.id()), "DOCUMENT", "CREATE", "VIEW");
        PrivateGroupDto group = privateGroupService.createPrivateGroup("alice", "Drafts");
        DocumentDto doc = createDoc("alice", type.id(), inPrivateGroup(group.id()), "Group member");

        submit("/private-groups/" + group.id() + "/share", asUser("alice"), "destinationType", "DOC_GROUP",
                "destinationId", String.valueOf(target.id()));

        assertThat(documentService.getDocument("alice", doc.id()).destination()).isEqualTo(inDocGroup(target.id()));
    }

    // ---------------------------------------------------------------- P5-9

    private ChangeRequestDto openChangeRequest(DocumentDto doc) {
        allow("submitter", Scope.workspace(ws.id()), "DOCUMENT", "VIEW", "SUBMIT_CHANGE_REQUEST");
        allow("assignee", Scope.workspace(ws.id()), "DOCUMENT", "VIEW", "UPDATE");
        allow("assignee2", Scope.workspace(ws.id()), "DOCUMENT", "VIEW", "UPDATE");
        allow("assigner", Scope.workspace(ws.id()), "DOCUMENT", "VIEW", "ASSIGN_CHANGE_REQUEST");
        allow("readonly", Scope.workspace(ws.id()), "DOCUMENT", "VIEW");
        return changeRequestService.submit("submitter", doc.id(),
                new SubmitChangeRequest("Please fix typos", RecipientType.USER, userId("assignee")));
    }

    @Test
    @DisplayName("P5-9: the document page shows open change requests with Reassign and Complete for permitted users")
    void shouldShowChangeRequestsWithActions() throws Exception {
        DocumentDto doc = createDoc(SU, type.id(), inWorkspace(ws.id()), "Doc");
        ChangeRequestDto cr = openChangeRequest(doc);

        assertThat(html("/documents/" + doc.id(), asSuperUser())).contains("Please fix typos").contains("Reassign")
                .contains("Complete").contains("/change-requests/" + cr.id() + "/reassign")
                .contains("/change-requests/" + cr.id() + "/complete");
    }

    @Test
    @DisplayName("P5-9: reassigning through the page hands the change request to the new user")
    void shouldReassignChangeRequest() throws Exception {
        DocumentDto doc = createDoc(SU, type.id(), inWorkspace(ws.id()), "Doc");
        ChangeRequestDto cr = openChangeRequest(doc);

        submit("/documents/" + doc.id() + "/change-requests/" + cr.id() + "/reassign", asUser("assigner"),
                "userId", String.valueOf(userId("assignee2")));

        assertThat(changeRequestService.list("assigner", doc.id())).singleElement()
                .satisfies(r -> assertThat(r.assigneeUserId()).isEqualTo(userId("assignee2")));
    }

    @Test
    @DisplayName("P5-9: completing through the page marks the change request completed")
    void shouldCompleteChangeRequest() throws Exception {
        DocumentDto doc = createDoc(SU, type.id(), inWorkspace(ws.id()), "Doc");
        ChangeRequestDto cr = openChangeRequest(doc);

        submit("/documents/" + doc.id() + "/change-requests/" + cr.id() + "/complete", asUser("assignee"));

        assertThat(changeRequestService.list("assignee", doc.id())).singleElement()
                .satisfies(r -> assertThat(r.status()).isEqualTo(ChangeRequestStatus.COMPLETED));
    }

    @Test
    @DisplayName("P5-9: a user without ASSIGN_CHANGE_REQUEST cannot reassign; the assignee is unchanged")
    void shouldNotReassign_whenUserLacksPermission() throws Exception {
        DocumentDto doc = createDoc(SU, type.id(), inWorkspace(ws.id()), "Doc");
        ChangeRequestDto cr = openChangeRequest(doc);

        int httpStatus = mvc.perform(post("/documents/" + doc.id() + "/change-requests/" + cr.id() + "/reassign")
                .with(asUser("readonly")).with(csrf()).param("userId", String.valueOf(userId("assignee2"))))
                .andReturn().getResponse().getStatus();

        assertThat(httpStatus).isEqualTo(403);

        assertThat(changeRequestService.list(SU, doc.id())).singleElement()
                .satisfies(r -> assertThat(r.assigneeUserId()).isEqualTo(userId("assignee")));
    }

    @Test
    @DisplayName("P5-9: a user without UPDATE cannot complete; the change request stays open")
    void shouldNotComplete_whenUserLacksPermission() throws Exception {
        DocumentDto doc = createDoc(SU, type.id(), inWorkspace(ws.id()), "Doc");
        ChangeRequestDto cr = openChangeRequest(doc);

        int httpStatus = mvc.perform(post("/documents/" + doc.id() + "/change-requests/" + cr.id() + "/complete")
                .with(asUser("readonly")).with(csrf())).andReturn().getResponse().getStatus();

        assertThat(httpStatus).isEqualTo(403);

        assertThat(changeRequestService.list(SU, doc.id())).singleElement()
                .satisfies(r -> assertThat(r.status()).isEqualTo(ChangeRequestStatus.CHANGE_REQUESTED));
    }

    // ---------------------------------------------------------------- P5-10

    private DocumentDto rejectedDocByAlice() {
        WorkspaceDto approvalWs = workspace(PublishingMode.APPROVAL);
        allow("alice", Scope.workspace(approvalWs.id()), "DOCUMENT", "CREATE", "VIEW");
        DocumentDto pending = createDoc("alice", type.id(), inWorkspace(approvalWs.id()), "Turned down");
        return documentService.rejectDocument(SU, pending.id());
    }

    @Test
    @DisplayName("P5-10: the rejected document page offers the author Keep private and Delete choices")
    void shouldOfferDispositionChoices_toAuthor() throws Exception {
        DocumentDto rejected = rejectedDocByAlice();

        assertThat(html("/documents/" + rejected.id())).contains("/documents/" + rejected.id() + "/disposition")
                .contains("KEEP_PRIVATE").contains("DELETE_AFTER_RETENTION");
    }

    @Test
    @DisplayName("P5-10: the author chooses Keep private and the document becomes a private document")
    void shouldKeepRejectedDocumentPrivate() throws Exception {
        DocumentDto rejected = rejectedDocByAlice();

        submit("/documents/" + rejected.id() + "/disposition", asUser("alice"), "disposition", "KEEP_PRIVATE");

        assertThat(documentService.getDocument("alice", rejected.id()).rejectionDisposition())
                .isEqualTo(RejectionDisposition.KEEP_PRIVATE);
    }

    @Test
    @DisplayName("P5-10: the author chooses Delete after retention and the choice is stored")
    void shouldMarkRejectedDocumentForDeletion() throws Exception {
        DocumentDto rejected = rejectedDocByAlice();

        submit("/documents/" + rejected.id() + "/disposition", asUser("alice"), "disposition",
                "DELETE_AFTER_RETENTION");

        assertThat(documentService.getDocument("alice", rejected.id()).rejectionDisposition())
                .isEqualTo(RejectionDisposition.DELETE_AFTER_RETENTION);
    }

    // ---------------------------------------------------------------- P5-11

    private DocumentDto docWithTwoVersions() {
        DocumentDto doc = createDoc("alice", type.id(), inWorkspace(ws.id()), "Evolving");
        documentService.updateDocument("alice", doc.id(),
                new UpdateDocumentRequest("Evolving", type.id(), CHANGED, Set.of()));
        return doc;
    }

    @Test
    @DisplayName("P5-11: the document page lists the versions with a link to each old version")
    void shouldListVersionsWithLinks() throws Exception {
        DocumentDto doc = docWithTwoVersions();

        assertThat(html("/documents/" + doc.id())).contains("/documents/" + doc.id() + "/versions/1")
                .contains("/documents/" + doc.id() + "/versions/2");
    }

    @Test
    @DisplayName("P5-11: the old version page shows that version's content, not the current one")
    void shouldShowOldVersionContent() throws Exception {
        DocumentDto doc = docWithTwoVersions();

        String body = html("/documents/" + doc.id() + "/versions/1");

        assertThat(body).contains("Evolving").contains(ORIGINAL).doesNotContain(CHANGED);
    }

    @Test
    @DisplayName("P5-11: a version that does not exist is 404")
    void shouldReturn404_whenVersionDoesNotExist() throws Exception {
        DocumentDto doc = docWithTwoVersions();
        mvc.perform(get("/documents/" + doc.id() + "/versions/2").with(asUser("alice")))
                .andExpect(status().isOk());

        mvc.perform(get("/documents/" + doc.id() + "/versions/99").with(asUser("alice")))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("P5-11: a user who cannot view the document is refused its old versions")
    void shouldRefuseVersionPage_whenUserCannotView() throws Exception {
        DocumentDto doc = docWithTwoVersions();
        userWithoutGrants("mallory");
        mvc.perform(get("/documents/" + doc.id() + "/versions/1").with(asUser("alice")))
                .andExpect(status().isOk());

        mvc.perform(get("/documents/" + doc.id() + "/versions/1").with(asUser("mallory")))
                .andExpect(status().isNotFound());
    }

    // ---------------------------------------------------------------- P5-12

    @Test
    @DisplayName("P5-12: searching by tags lists only the accessible documents carrying all tags")
    void shouldSearchByTags_listingAccessibleDocumentsOnly() throws Exception {
        WorkspaceDto hiddenWs = workspace(PublishingMode.DIRECT);
        docWithTags("alice", "Visible tagged", ws.id(), "a", "b");
        docWithTags("alice", "Visible only a", ws.id(), "a");
        docWithTags(SU, "Hidden tagged", hiddenWs.id(), "a", "b");

        String body = html("/search?tags=a,b");

        assertThat(body).contains("Visible tagged").doesNotContain("Visible only a").doesNotContain("Hidden tagged");
    }

    @Test
    @DisplayName("P5-12: the navbar has a search box that submits tags to /search")
    void shouldShowSearchBoxInNavbar() throws Exception {
        assertThat(html("/")).contains("action=\"/search\"").contains("name=\"tags\"");
    }

    @Test
    @DisplayName("P5-12: the search page requires login")
    void shouldRedirectToLogin_whenAnonymousSearches() throws Exception {
        mvc.perform(get("/search?tags=a")).andExpect(status().is3xxRedirection());
    }

    // ---------------------------------------------------------------- P5-13

    @Test
    @DisplayName("P5-13: the document page links to the Markdown and ZIP exports")
    void shouldLinkToExports() throws Exception {
        DocumentDto doc = createDoc("alice", type.id(), inWorkspace(ws.id()), "Exportable");

        assertThat(html("/documents/" + doc.id())).contains("/api/documents/" + doc.id() + "/export?format=md")
                .contains("/api/documents/" + doc.id() + "/export?format=zip");
    }

    // ---------------------------------------------------------------- P5-14

    @Test
    @DisplayName("P5-14: the document and version pages show dates in the configured date format")
    void shouldFormatDates_withConfiguredFormat() throws Exception {
        settingsService.updateSettings(SU, new AppSettingsDto("yyyy.MM.dd", 30, false, "INFO"));
        DocumentDto doc = docWithTwoVersions();

        assertThat(html("/documents/" + doc.id())).contains("2030.01.01");
        assertThat(html("/documents/" + doc.id() + "/versions/1")).contains("2030.01.01");
    }

    @Test
    @DisplayName("P5-14: the navbar shows management links only to users who are permitted")
    void shouldShowNavbarLinks_onlyWhenPermitted() throws Exception {
        allow("typeAdmin", Scope.global(), "DOCUMENT_TYPE", "VIEW");

        assertThat(html("/", asUser("typeAdmin"))).contains("/document-types");
        assertThat(html("/", asUser("alice"))).doesNotContain("/document-types").doesNotContain("/workspaces/new");
    }

    @Test
    @DisplayName("P5-14: a hidden link does not grant access, new routes stay protected server-side")
    void shouldEnforcePermissions_regardlessOfLinks() throws Exception {
        mvc.perform(get("/document-types").with(asUser("alice"))).andExpect(status().isForbidden());
        mvc.perform(get("/workspaces/new").with(asUser("alice"))).andExpect(status().isForbidden());
        mvc.perform(get("/document-types")).andExpect(status().is3xxRedirection());
    }

    @Test
    @DisplayName("P5-14: new form POSTs without a CSRF token are refused")
    void shouldRefuseNewFormPosts_withoutCsrf() throws Exception {
        mvc.perform(post("/document-types").with(asSuperUser()).param("name", "NoCsrf").param("description", "x"))
                .andExpect(status().isForbidden());

        assertThat(documentTypeService.listDocumentTypes(SU)).extracting(DocumentTypeDto::name)
                .doesNotContain("NoCsrf");
    }
}
