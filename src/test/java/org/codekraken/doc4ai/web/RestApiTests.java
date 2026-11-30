package org.codekraken.doc4ai.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Set;

import org.codekraken.doc4ai.changerequest.domain.RecipientType;
import org.codekraken.doc4ai.document.domain.DocumentStatus;
import org.codekraken.doc4ai.document.dto.CreateDocumentRequest;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.doctype.dto.DocumentTypeDto;
import org.codekraken.doc4ai.notification.NotificationService;
import org.codekraken.doc4ai.notification.domain.NotificationType;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.workspace.domain.PublishingMode;
import org.codekraken.doc4ai.workspace.dto.WorkspaceDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;

/** P4-20: the REST API under /api delegates to the services as the logged-in user. */
class RestApiTests extends WebTestSupport {

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private org.codekraken.doc4ai.token.McpTokenService tokenService;

    private DocumentTypeDto type;
    private WorkspaceDto direct;
    private WorkspaceDto approval;

    @BeforeEach
    void setUp() {
        type = docType();
        direct = workspace(PublishingMode.DIRECT);
        approval = workspaceService.createWorkspace(SU,
                new org.codekraken.doc4ai.workspace.dto.WorkspaceRequest("Approval ws", "d", PublishingMode.APPROVAL));
        allow("author", Scope.workspace(direct.id()), "DOCUMENT", "CREATE", "UPDATE", "VIEW", "DELETE");
        allow("author", Scope.workspace(approval.id()), "DOCUMENT", "CREATE", "UPDATE", "VIEW");
        allow("approver", Scope.workspace(approval.id()), "DOCUMENT", "APPROVE", "REJECT", "VIEW");
    }

    private String documentJson(String title, String content, String tags, String destinationType, Long id) {
        return """
                {"title":"%s","documentTypeId":%d,"content":"%s","tags":[%s],
                 "destination":{"type":"%s","id":%s}}""".formatted(title, type.id(), content, tags,
                destinationType, id);
    }

    private DocumentDto published(String title) {
        return createDoc("author", type.id(), inWorkspace(direct.id()), title);
    }

    private DocumentDto pending(String title) {
        return createDoc("author", type.id(), inWorkspace(approval.id()), title);
    }

    private long idOf(MvcResult result) throws Exception {
        return ((Number) com.jayway.jsonpath.JsonPath.read(result.getResponse().getContentAsString(), "$.id"))
                .longValue();
    }

    @Test
    @DisplayName("P4-20: POST /api/workspaces creates a workspace and GET lists it")
    void shouldCreateAndListWorkspaces() throws Exception {
        mvc.perform(post("/api/workspaces").with(asSuperUser()).with(csrf()).contentType(JSON)
                .content("{\"name\":\"Handbook\",\"description\":\"All guides\",\"publishingMode\":\"APPROVAL\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Handbook"))
                .andExpect(jsonPath("$.publishingMode").value("APPROVAL"));

        mvc.perform(get("/api/workspaces").with(asSuperUser()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name=='Handbook')].description").value("All guides"));
    }

    @Test
    @DisplayName("P4-20: workspace can be fetched by id with its description")
    void shouldGetWorkspaceById() throws Exception {
        mvc.perform(get("/api/workspaces/" + direct.id()).with(asSuperUser()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(direct.id()))
                .andExpect(jsonPath("$.name").value(direct.name()));
    }

    @Test
    @DisplayName("P4-20: doc groups are created under a workspace, listed and fetched by id")
    void shouldCreateListAndGetDocGroups() throws Exception {
        MvcResult created = mvc.perform(post("/api/workspaces/" + direct.id() + "/doc-groups")
                .with(asSuperUser()).with(csrf()).contentType(JSON)
                .content("{\"name\":\"Runbooks\",\"description\":\"Ops\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Runbooks"))
                .andExpect(jsonPath("$.workspaceId").value(direct.id()))
                .andExpect(jsonPath("$.effectivePublishingMode").value("DIRECT"))
                .andReturn();

        mvc.perform(get("/api/workspaces/" + direct.id() + "/doc-groups").with(asSuperUser()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Runbooks"));
        mvc.perform(get("/api/doc-groups/" + idOf(created)).with(asSuperUser()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Ops"));
    }

    @Test
    @DisplayName("P4-20: document types are created and listed")
    void shouldCreateAndListDocumentTypes() throws Exception {
        mvc.perform(post("/api/document-types").with(asSuperUser()).with(csrf()).contentType(JSON)
                .content("{\"name\":\"Runbook\",\"description\":\"Ops steps\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Runbook"));

        mvc.perform(get("/api/document-types").with(asUser("author")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name=='Guide')]").isNotEmpty())
                .andExpect(jsonPath("$[?(@.name=='Runbook')]").isNotEmpty());
    }

    @Test
    @DisplayName("P4-20: POST /api/documents creates a document in a DIRECT workspace as the logged-in user")
    void shouldCreateDocument_asLoggedInUser() throws Exception {
        mvc.perform(post("/api/documents").with(asUser("author")).with(csrf()).contentType(JSON)
                .content(documentJson("Onboarding", "Welcome", "\"hr\",\"new\"", "WORKSPACE", direct.id())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Onboarding"))
                .andExpect(jsonPath("$.content").value("Welcome"))
                .andExpect(jsonPath("$.authorUsername").value("author"))
                .andExpect(jsonPath("$.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.currentVersion").value(1))
                .andExpect(jsonPath("$.tags.length()").value(2))
                .andExpect(jsonPath("$.destination.type").value("WORKSPACE"))
                .andExpect(jsonPath("$.destination.id").value(direct.id()));
    }

    @Test
    @DisplayName("P4-20: GET /api/documents/{id} returns the document and GET /api/documents lists by destination")
    void shouldGetAndListDocuments() throws Exception {
        DocumentDto doc = published("Runbook one");

        mvc.perform(get("/api/documents/" + doc.id()).with(asUser("author")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Runbook one"))
                .andExpect(jsonPath("$.documentTypeName").value("Guide"));
        mvc.perform(get("/api/documents").param("destinationType", "WORKSPACE")
                .param("destinationId", String.valueOf(direct.id())).with(asUser("author")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Runbook one"));
    }

    @Test
    @DisplayName("P4-20: GET /api/documents without a destination lists the accessible documents")
    void shouldListAccessibleDocuments_whenNoDestinationGiven() throws Exception {
        published("Visible to author");

        mvc.perform(get("/api/documents").with(asUser("author")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.title=='Visible to author')]").isNotEmpty());
    }

    @Test
    @DisplayName("P4-20: PUT /api/documents/{id} updates a published document in a DIRECT workspace")
    void shouldUpdateDocument() throws Exception {
        DocumentDto doc = published("Old title");

        mvc.perform(put("/api/documents/" + doc.id()).with(asUser("author")).with(csrf()).contentType(JSON)
                .content("{\"title\":\"New title\",\"documentTypeId\":%d,\"content\":\"New body\",\"tags\":[\"x\"]}"
                        .formatted(type.id())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("New title"))
                .andExpect(jsonPath("$.content").value("New body"))
                .andExpect(jsonPath("$.currentVersion").value(2));
    }

    @Test
    @DisplayName("P4-20: DELETE /api/documents/{id} removes the document")
    void shouldDeleteDocument() throws Exception {
        DocumentDto doc = published("To delete");

        mvc.perform(delete("/api/documents/" + doc.id()).with(asUser("author")).with(csrf()))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/documents/" + doc.id()).with(asUser("author")))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("P4-20: POST /api/documents/{id}/approve publishes a pending document")
    void shouldApproveDocument() throws Exception {
        DocumentDto doc = pending("Waiting");

        mvc.perform(post("/api/documents/" + doc.id() + "/approve").with(asUser("approver")).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.currentVersion").value(1));
    }

    @Test
    @DisplayName("P4-20: POST /api/documents/{id}/reject rejects a pending document and the author chooses a disposition")
    void shouldRejectDocument_andAcceptDisposition() throws Exception {
        DocumentDto doc = pending("Weak draft");

        mvc.perform(post("/api/documents/" + doc.id() + "/reject").with(asUser("approver")).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));
        mvc.perform(post("/api/documents/" + doc.id() + "/disposition").with(asUser("author")).with(csrf())
                .contentType(JSON).content("{\"disposition\":\"KEEP_PRIVATE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PRIVATE"))
                .andExpect(jsonPath("$.destination.type").value("PRIVATE"));
    }

    @Test
    @DisplayName("P4-20: POST /api/documents/{id}/move moves a document to another workspace")
    void shouldMoveDocument() throws Exception {
        allow("author", Scope.workspace(approval.id()), "DOCUMENT", "UPDATE", "CREATE");
        DocumentDto doc = published("Traveller");
        WorkspaceDto target = workspace(PublishingMode.DIRECT);
        allow("author", Scope.workspace(target.id()), "DOCUMENT", "CREATE", "VIEW");

        mvc.perform(post("/api/documents/" + doc.id() + "/move").with(asUser("author")).with(csrf())
                .contentType(JSON)
                .content("{\"type\":\"WORKSPACE\",\"id\":%d}".formatted(target.id())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.destination.id").value(target.id()));
    }

    @Test
    @DisplayName("P4-20: versions and reviews are listed for a document")
    void shouldListVersionsAndReviews() throws Exception {
        DocumentDto doc = pending("Reviewed");
        documentService.approveDocument("approver", doc.id());

        mvc.perform(get("/api/documents/" + doc.id() + "/versions").with(asUser("approver")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].number").value(1))
                .andExpect(jsonPath("$[0].content").value(ORIGINAL));
        mvc.perform(get("/api/documents/" + doc.id() + "/reviews").with(asUser("approver")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].reviewer").value("approver"))
                .andExpect(jsonPath("$[0].decision").value("APPROVED"));
    }

    @Test
    @DisplayName("P4-20: suggestions can be added to a pending document and listed")
    void shouldAddAndListSuggestions() throws Exception {
        allow("reviewer", Scope.workspace(approval.id()), "DOCUMENT", "VIEW", "ADD_SUGGESTION");
        DocumentDto doc = pending("Needs ideas");

        mvc.perform(post("/api/documents/" + doc.id() + "/suggestions").with(asUser("reviewer")).with(csrf())
                .contentType(JSON).content("{\"proposedContent\":\"Better text\",\"comment\":\"clearer\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.proposedContent").value("Better text"))
                .andExpect(jsonPath("$.author").value("reviewer"));

        mvc.perform(get("/api/documents/" + doc.id() + "/suggestions").with(asUser("reviewer")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].comment").value("clearer"))
                .andExpect(jsonPath("$[0].status").value("OPEN"));
    }

    @Test
    @DisplayName("P4-20: change requests can be submitted to a user and listed")
    void shouldSubmitAndListChangeRequests() throws Exception {
        allow("submitter", Scope.workspace(direct.id()), "DOCUMENT", "VIEW", "SUBMIT_CHANGE_REQUEST");
        allow("assignee", Scope.workspace(direct.id()), "DOCUMENT", "VIEW", "UPDATE");
        DocumentDto doc = published("Needs change");

        mvc.perform(post("/api/documents/" + doc.id() + "/change-requests").with(asUser("submitter")).with(csrf())
                .contentType(JSON)
                .content("{\"message\":\"Fix typo\",\"recipientType\":\"%s\",\"targetUserId\":%d}"
                        .formatted(RecipientType.USER, userId("assignee"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").value("Fix typo"));

        mvc.perform(get("/api/documents/" + doc.id() + "/change-requests").with(asUser("submitter")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].message").value("Fix typo"));
    }

    @Test
    @DisplayName("P4-20: POST /api/documents/{id}/share moves a private document into a workspace")
    void shouldShareDocument() throws Exception {
        DocumentDto privateDoc = createDoc("author", type.id(), privateRoot(), "Mine");

        mvc.perform(post("/api/documents/" + privateDoc.id() + "/share").with(asUser("author")).with(csrf())
                .contentType(JSON).content("{\"type\":\"WORKSPACE\",\"id\":%d}".formatted(direct.id())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.destination.type").value("WORKSPACE"))
                .andExpect(jsonPath("$.status").value("PUBLISHED"));
    }

    @Test
    @DisplayName("P4-20: private groups are created and listed for the logged-in user only")
    void shouldCreateAndListPrivateGroups() throws Exception {
        userWithoutGrants("other");

        mvc.perform(post("/api/private-groups").with(asUser("author")).with(csrf()).contentType(JSON)
                .content("{\"name\":\"Drafts\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Drafts"));

        mvc.perform(get("/api/private-groups").with(asUser("author")))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Drafts"));
        mvc.perform(get("/api/private-groups").with(asUser("other")))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("P4-20: creating a token returns the secret once; listing never shows it; delete revokes it")
    void shouldReturnSecretOnlyOnTokenCreation() throws Exception {
        MvcResult created = mvc.perform(post("/api/tokens").with(asUser("author")).with(csrf()).contentType(JSON)
                .content("{\"name\":\"agent\",\"expiresInDays\":30}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("agent"))
                .andExpect(jsonPath("$.secret").isNotEmpty())
                .andReturn();
        String secret = com.jayway.jsonpath.JsonPath.read(created.getResponse().getContentAsString(), "$.secret");

        MvcResult listed = mvc.perform(get("/api/tokens").with(asUser("author")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("agent"))
                .andExpect(jsonPath("$[0].secret").doesNotExist())
                .andReturn();
        assertThat(listed.getResponse().getContentAsString()).doesNotContain(secret);

        mvc.perform(delete("/api/tokens/" + idOf(created)).with(asUser("author")).with(csrf()))
                .andExpect(status().isNoContent());
        assertThat(tokenService.validate(secret)).isEmpty();
    }

    @Test
    @DisplayName("P4-20: notifications are listed, counted unread and marked read for the logged-in user")
    void shouldListCountAndMarkNotificationsRead() throws Exception {
        notificationService.notifyUser(userId("author"), NotificationType.DOCUMENT_APPROVED, null, "Your doc is live");

        mvc.perform(get("/api/notifications").with(asUser("author")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].message").value("Your doc is live"))
                .andExpect(jsonPath("$[0].type").value("DOCUMENT_APPROVED"))
                .andExpect(jsonPath("$[0].read").value(false));
        mvc.perform(get("/api/notifications/unread-count").with(asUser("author")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(1));

        long id = notificationService.list("author").get(0).id();
        mvc.perform(post("/api/notifications/" + id + "/read").with(asUser("author")).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/notifications/unread-count").with(asUser("author")))
                .andExpect(jsonPath("$.count").value(0));
    }

    @Test
    @DisplayName("P4-20: GET /api/search?tags= returns accessible documents carrying all given tags")
    void shouldSearchByTags() throws Exception {
        documentService.createDocument("author", new CreateDocumentRequest("Tagged", type.id(), ORIGINAL,
                Set.of("alpha", "beta"), inWorkspace(direct.id())));
        documentService.createDocument("author", new CreateDocumentRequest("Half tagged", type.id(), ORIGINAL,
                Set.of("alpha"), inWorkspace(direct.id())));

        mvc.perform(get("/api/search").param("tags", "alpha,beta").with(asUser("author")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Tagged"));
    }

    @Test
    @DisplayName("P4-20: export as md returns the Markdown content as a download")
    void shouldExportMarkdown() throws Exception {
        DocumentDto doc = published("Exported");

        mvc.perform(get("/api/documents/" + doc.id() + "/export").param("format", "md").with(asUser("author")))
                .andExpect(status().isOk())
                .andExpect(content().string(ORIGINAL))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Content-Disposition", org.hamcrest.Matchers.containsString("Exported.md")));
    }

    @Test
    @DisplayName("P4-20: export as zip returns a zip archive")
    void shouldExportZip() throws Exception {
        DocumentDto doc = published("Zipped");

        MvcResult result = mvc.perform(get("/api/documents/" + doc.id() + "/export").param("format", "zip")
                .with(asUser("author")))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/zip"))
                .andReturn();

        byte[] bytes = result.getResponse().getContentAsByteArray();
        assertThat(bytes).startsWith((byte) 'P', (byte) 'K');
    }

    @Test
    @DisplayName("P4-20: export with an unsupported format is a client error")
    void shouldRejectUnsupportedExportFormat() throws Exception {
        DocumentDto doc = published("Odd format");

        mvc.perform(get("/api/documents/" + doc.id() + "/export").param("format", "pdf").with(asUser("author")))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("P4-20 / P4-13: GET /api/users/search returns at most 10 matching active users")
    void shouldSearchUsers_atMostTen() throws Exception {
        for (int i = 0; i < 12; i++) {
            createUser("Match Person " + i, "match" + i);
        }
        createUser("Unrelated", "zed");

        mvc.perform(get("/api/users/search").param("q", "match").with(asUser("author")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(10))
                .andExpect(jsonPath("$[?(@.username=='zed')]").isEmpty());
    }

    @Test
    @DisplayName("GET /api/destinations/search finds workspaces by name and offers nothing for PRIVATE")
    void shouldSearchDestinations_byTypeAndName() throws Exception {
        mvc.perform(get("/api/destinations/search").param("type", "WORKSPACE").param("q", "approval")
                        .with(asUser(SU)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(approval.id()))
                .andExpect(jsonPath("$[0].name").value("Approval ws"));

        mvc.perform(get("/api/destinations/search").param("type", "PRIVATE").with(asUser(SU)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("P4-20: document status values are the service's, e.g. a private document stays PRIVATE")
    void shouldReportPrivateStatus() throws Exception {
        DocumentDto privateDoc = createDoc("author", type.id(), privateRoot(), "Secret notes");

        mvc.perform(get("/api/documents/" + privateDoc.id()).with(asUser("author")))
                .andExpect(jsonPath("$.status").value(DocumentStatus.PRIVATE.name()));
    }
}
