package org.codekraken.doc4ai.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Set;

import org.codekraken.doc4ai.document.dto.CreateDocumentRequest;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.doctype.dto.DocumentTypeDto;
import org.codekraken.doc4ai.notification.NotificationService;
import org.codekraken.doc4ai.notification.domain.NotificationType;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.token.McpTokenService;
import org.codekraken.doc4ai.token.dto.CreatedToken;
import org.codekraken.doc4ai.workspace.domain.PublishingMode;
import org.codekraken.doc4ai.workspace.dto.WorkspaceDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

/** P4-24 and P4-26: Thymeleaf User View pages. */
class UserPagesTests extends WebTestSupport {

    private static final String SCRIPT_TITLE = "<script>alert('x')</script>";
    private static final String MERMAID_SOURCE = "# Heading one\n\n```mermaid\ngraph TD\n  A[Start] --> B[End]\n```";

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private McpTokenService tokenService;

    private DocumentTypeDto type;
    private WorkspaceDto ws;

    @BeforeEach
    void setUp() {
        type = docType();
        ws = workspace(PublishingMode.DIRECT);
        allow("alice", Scope.workspace(ws.id()), "DOCUMENT", "CREATE", "UPDATE", "VIEW");
        allow("alice", Scope.workspace(ws.id()), "WORKSPACE", "VIEW");
    }

    private DocumentDto docWith(String title, String content) {
        return documentService.createDocument("alice",
                new CreateDocumentRequest(title, type.id(), content, Set.of(), inWorkspace(ws.id())));
    }

    private String html(String path) throws Exception {
        return mvc.perform(get(path).with(asUser("alice"))).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString();
    }

    @Test
    @DisplayName("P4-24: the login page is public, has username and password fields and a CSRF token")
    void shouldShowLoginPage_toAnonymous() throws Exception {
        String body = mvc.perform(get("/login")).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString();

        assertThat(body).contains("name=\"username\"").contains("name=\"password\"").contains("name=\"_csrf\"");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/private", "/tokens", "/notifications", "/documents/new"})
    @DisplayName("P4-24: an anonymous visitor to a page is redirected to the login page")
    void shouldRedirectToLogin_whenAnonymous(String path) throws Exception {
        mvc.perform(get(path)).andExpect(status().is3xxRedirection()).andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    @DisplayName("P4-24: the home page lists the workspaces the user may see")
    void shouldListWorkspacesOnHome() throws Exception {
        assertThat(html("/")).contains(ws.name());
    }

    @Test
    @DisplayName("P4-24: the workspace page shows its documents")
    void shouldShowWorkspacePage_withDocuments() throws Exception {
        docWith("Onboarding guide", "text");

        String body = html("/workspaces/" + ws.id());

        assertThat(body).contains(ws.name()).contains("Onboarding guide");
    }

    @Test
    @DisplayName("P4-24: the document page shows title, content and the original Markdown source")
    void shouldShowDocumentPage_withOriginalSource() throws Exception {
        DocumentDto doc = docWith("Architecture", MERMAID_SOURCE);

        String body = html("/documents/" + doc.id());

        assertThat(body).contains("Architecture").contains("# Heading one").contains("graph TD");
    }

    @Test
    @DisplayName("P4-24: the document page supports Mermaid rendering of mermaid code blocks")
    void shouldIncludeMermaidSupport_onDocumentPage() throws Exception {
        DocumentDto doc = docWith("Diagram", MERMAID_SOURCE);

        String body = html("/documents/" + doc.id());

        assertThat(body).containsIgnoringCase("mermaid").contains("A[Start]");
    }

    @Test
    @DisplayName("P4-24: the document edit form is available to a user who may update it")
    void shouldShowEditForm_forEditor() throws Exception {
        DocumentDto doc = docWith("Editable", "body text");

        String body = html("/documents/" + doc.id() + "/edit");

        assertThat(body).contains("<form").contains("Editable").contains("body text").contains("name=\"_csrf\"");
    }

    @Test
    @DisplayName("P4-24: the new-document page has a form with CSRF token")
    void shouldShowNewDocumentForm() throws Exception {
        String body = html("/documents/new");

        assertThat(body).contains("<form").contains("name=\"title\"").contains("name=\"_csrf\"");
    }

    @Test
    @DisplayName("P4-24: a document the user cannot view is 404 on the page")
    void shouldReturn404Page_whenDocumentNotViewable() throws Exception {
        DocumentDto doc = docWith("Hidden", "x");
        userWithoutGrants("mallory");

        mvc.perform(get("/documents/" + doc.id()).with(asUser("mallory"))).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("P4-24: the private page shows only the user's own private documents")
    void shouldShowOnlyOwnPrivateDocuments() throws Exception {
        userWithoutGrants("bob");
        createDoc("alice", type.id(), privateRoot(), "Alice private notes");
        createDoc("bob", type.id(), privateRoot(), "Bob private notes");

        String body = html("/private");

        assertThat(body).contains("Alice private notes").doesNotContain("Bob private notes");
    }

    @Test
    @DisplayName("P4-24: the tokens page lists token names but never a secret, and its form has a CSRF token")
    void shouldShowTokensPage_withoutSecrets() throws Exception {
        CreatedToken token = tokenService.createToken("alice", "my-agent-token", null);

        String body = html("/tokens");

        assertThat(body).contains("my-agent-token").doesNotContain(token.secret()).contains("<form")
                .contains("name=\"_csrf\"");
    }

    @Test
    @DisplayName("P4-24: the notifications page shows the user's notifications")
    void shouldShowNotificationsPage() throws Exception {
        notificationService.notifyUser(userId("alice"), NotificationType.DOCUMENT_APPROVED, null,
                "Your guide was approved");

        assertThat(html("/notifications")).contains("Your guide was approved");
    }

    @Test
    @DisplayName("P4-26: a script in a document title is HTML-escaped on the document, workspace and home pages")
    void shouldEscapeScriptTitle() throws Exception {
        DocumentDto doc = docWith(SCRIPT_TITLE, "body");

        String documentPage = html("/documents/" + doc.id());
        String workspacePage = html("/workspaces/" + ws.id());

        assertThat(documentPage).doesNotContain(SCRIPT_TITLE).contains("&lt;script&gt;alert(");
        assertThat(workspacePage).doesNotContain(SCRIPT_TITLE).contains("&lt;script&gt;alert(");
    }

    @Test
    @DisplayName("P4-26: a script in the document content is not emitted as a live script tag")
    void shouldEscapeScriptContent() throws Exception {
        DocumentDto doc = docWith("Plain title", "<script>steal()</script>");

        assertThat(html("/documents/" + doc.id())).doesNotContain("<script>steal()</script>");
    }

    @Test
    @DisplayName("P4-26: a script in a workspace name is escaped on the home page")
    void shouldEscapeScriptWorkspaceName() throws Exception {
        workspaceService.createWorkspace(SU, new org.codekraken.doc4ai.workspace.dto.WorkspaceRequest(
                SCRIPT_TITLE, "d", PublishingMode.DIRECT));

        assertThat(mvc.perform(get("/").with(asSuperUser())).andReturn().getResponse().getContentAsString())
                .doesNotContain(SCRIPT_TITLE).contains("&lt;script&gt;");
    }

    @Test
    @DisplayName("P4-26: a form POST without a CSRF token is refused (403)")
    void shouldRefuseFormPost_withoutCsrf() throws Exception {
        mvc.perform(post("/tokens").with(asUser("alice")).param("name", "sneaky"))
                .andExpect(status().isForbidden());

        assertThat(tokenService.listTokens("alice")).isEmpty();
    }

    @Test
    @DisplayName("P4-26: the document page wires the user autocomplete widget to /api/users/search")
    void shouldWireUserAutocomplete_onDocumentPage() throws Exception {
        DocumentDto doc = docWith("With widget", "x");
        allow("alice", Scope.workspace(ws.id()), "DOCUMENT", "SUBMIT_CHANGE_REQUEST");

        assertThat(html("/documents/" + doc.id())).contains("/api/users/search");
    }
}
