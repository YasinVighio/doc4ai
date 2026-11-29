package org.codekraken.doc4ai.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.codekraken.doc4ai.Phase3TestSupport;
import org.codekraken.doc4ai.changerequest.domain.RecipientType;
import org.codekraken.doc4ai.changerequest.dto.SubmitChangeRequest;
import org.codekraken.doc4ai.document.domain.DocumentStatus;
import org.codekraken.doc4ai.document.dto.CreateDocumentRequest;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.doctype.dto.DocumentTypeDto;
import org.codekraken.doc4ai.mcp.exception.McpToolException;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.workspace.domain.PublishingMode;
import org.codekraken.doc4ai.workspace.dto.WorkspaceDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class McpToolServiceTests extends Phase3TestSupport {

    private static final Set<String> EXPECTED_TOOLS = Set.of("create_doc", "fetch_doc", "update_doc", "list_doc",
            "search_doc", "create_workspace", "fetch_workspace", "update_workspace", "list_workspace",
            "create_doc_group", "fetch_doc_group", "update_doc_group", "list_doc_group");

    @Autowired
    private McpToolService tools;

    private DocumentTypeDto type;
    private WorkspaceDto openWs;
    private WorkspaceDto hiddenWs;

    @BeforeEach
    void setUp() {
        type = docType();
        openWs = workspace(PublishingMode.DIRECT);
        hiddenWs = workspace(PublishingMode.DIRECT);
        allow("author", Scope.workspace(openWs.id()), "DOCUMENT", "CREATE", "UPDATE", "VIEW");
        allow("reader", Scope.workspace(openWs.id()), "DOCUMENT", "VIEW");
        allow("reader", Scope.workspace(openWs.id()), "WORKSPACE", "VIEW");
        userWithoutGrants("outsider");
    }

    private DocumentDto docWithTags(String title, long workspaceId, String... tags) {
        return documentService.createDocument(SU, new CreateDocumentRequest(title, type.id(), ORIGINAL,
                Set.of(tags), inWorkspace(workspaceId)));
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> items(Map<String, Object> result) {
        return (List<Map<String, Object>>) result.get("items");
    }

    // ---- P4-2

    @Test
    @DisplayName("P4-2: exactly the thirteen specified tools exist and none can delete a workspace or doc group")
    void shouldRegisterExactlyTheSpecifiedTools() {
        assertThat(tools.toolNames()).containsExactlyInAnyOrderElementsOf(EXPECTED_TOOLS);
        assertThat(tools.toolNames()).noneMatch(name -> name.contains("delete"));
    }

    @Test
    @DisplayName("P4-2: calling an unknown tool is an error")
    void shouldFail_whenToolIsUnknown() {
        assertThatThrownBy(() -> tools.call("author", "delete_workspace", Map.of("id", openWs.id())))
                .isInstanceOf(McpToolException.class);
    }

    // ---- P4-3

    @Test
    @DisplayName("P4-3: create_doc runs as the token's user and stores the document under that author")
    void shouldCreateDocumentAsCaller_whenCreateDocCalled() {
        Map<String, Object> result = tools.call("author", "create_doc", Map.of(
                "title", "From agent", "documentTypeId", type.id(), "content", "Body",
                "tags", List.of("java"), "destinationType", "WORKSPACE", "destinationId", openWs.id()));

        long id = ((Number) result.get("id")).longValue();
        DocumentDto stored = documentService.getDocument(SU, id);
        assertThat(stored.authorUsername()).isEqualTo("author");
        assertThat(stored.title()).isEqualTo("From agent");
        assertThat(stored.content()).isEqualTo("Body");
    }

    @Test
    @DisplayName("P4-3: create_doc is denied for a user without CREATE and nothing is stored")
    void shouldDenyCreateDoc_whenCallerLacksPermission() {
        Integer before = jdbc.queryForObject("select count(*) from document", Integer.class);

        assertThatThrownBy(() -> tools.call("reader", "create_doc", Map.of(
                "title", "Nope", "documentTypeId", type.id(), "content", "Body",
                "tags", List.of(), "destinationType", "WORKSPACE", "destinationId", openWs.id())))
                .isInstanceOf(McpToolException.class);

        assertThat(jdbc.queryForObject("select count(*) from document", Integer.class)).isEqualTo(before);
    }

    @Test
    @DisplayName("P4-3: update_doc applies the same permission rules as the service")
    void shouldUpdateDoc_whenCallerMayUpdateAndDenyWhenNot() {
        DocumentDto doc = docWithTags("Doc", openWs.id());

        tools.call("author", "update_doc", Map.of("id", doc.id(), "title", "Renamed",
                "documentTypeId", type.id(), "content", CHANGED, "tags", List.of()));

        assertThat(documentService.getDocument(SU, doc.id()).content()).isEqualTo(CHANGED);
        assertThatThrownBy(() -> tools.call("reader", "update_doc", Map.of("id", doc.id(), "title", "Hijack",
                "documentTypeId", type.id(), "content", "Evil", "tags", List.of())))
                .isInstanceOf(McpToolException.class);
        assertThat(documentService.getDocument(SU, doc.id()).content()).isEqualTo(CHANGED);
    }

    @Test
    @DisplayName("P4-3: a denied fetch looks exactly like a fetch of a document that does not exist")
    void shouldNotDiscloseExistence_whenFetchDenied() {
        DocumentDto hidden = docWithTags("Secret", hiddenWs.id());

        Throwable denied = org.assertj.core.api.Assertions.catchThrowable(
                () -> tools.call("reader", "fetch_doc", Map.of("id", hidden.id())));
        Throwable missing = org.assertj.core.api.Assertions.catchThrowable(
                () -> tools.call("reader", "fetch_doc", Map.of("id", 987654L)));

        assertThat(denied).isInstanceOf(McpToolException.class);
        assertThat(missing).isInstanceOf(McpToolException.class);
        assertThat(denied.getMessage()).isEqualTo(missing.getMessage());
        assertThat(denied.getMessage()).doesNotContain("Secret");
    }

    @Test
    @DisplayName("P4-3: workspace tools create for the Super User, deny a plain user and list only viewable ones")
    void shouldApplyWorkspacePermissions_whenWorkspaceToolsCalled() {
        Map<String, Object> created = tools.call(SU, "create_workspace", Map.of(
                "name", "Agent WS", "description", "d", "publishingMode", "DIRECT"));

        assertThat(workspaceService.getWorkspace(SU, ((Number) created.get("id")).longValue()).name())
                .isEqualTo("Agent WS");
        assertThatThrownBy(() -> tools.call("outsider", "create_workspace", Map.of(
                "name", "Nope", "description", "d", "publishingMode", "DIRECT")))
                .isInstanceOf(McpToolException.class);
        assertThat(items(tools.call("reader", "list_workspace", Map.of())))
                .extracting(w -> ((Number) w.get("id")).longValue())
                .containsExactly(openWs.id());
    }

    @Test
    @DisplayName("P4-3: doc group tools create, fetch and list through the services")
    void shouldCreateFetchAndListDocGroups_whenDocGroupToolsCalled() {
        Map<String, Object> created = tools.call(SU, "create_doc_group", Map.of(
                "workspaceId", openWs.id(), "name", "Team A", "description", "d"));
        long id = ((Number) created.get("id")).longValue();

        assertThat(tools.call(SU, "fetch_doc_group", Map.of("id", id)).get("name")).isEqualTo("Team A");
        assertThat(items(tools.call(SU, "list_doc_group", Map.of("workspaceId", openWs.id()))))
                .extracting(g -> g.get("name")).containsExactly("Team A");
    }

    // ---- P4-4

    @Test
    @DisplayName("P4-4: fetch_doc returns content, metadata, status, version, reviews, suggestions and change requests")
    void shouldReturnFullDocument_whenFetchDocCalled() {
        WorkspaceDto approvalWs = workspace(PublishingMode.APPROVAL);
        allow("author", Scope.workspace(approvalWs.id()), "DOCUMENT", "CREATE", "VIEW");
        allow("approver", Scope.workspace(approvalWs.id()), "DOCUMENT", "APPROVE", "VIEW");
        allow("suggester", Scope.workspace(approvalWs.id()), "DOCUMENT", "VIEW", "ADD_SUGGESTION");
        allow("submitter", Scope.workspace(approvalWs.id()), "DOCUMENT", "VIEW", "SUBMIT_CHANGE_REQUEST");
        allow("editor", Scope.workspace(approvalWs.id()), "DOCUMENT", "VIEW", "UPDATE");
        DocumentDto doc = documentService.createDocument("author", new CreateDocumentRequest("Full doc", type.id(),
                "Full body", Set.of("java"), inWorkspace(approvalWs.id())));
        suggestionService.addSuggestion("suggester", doc.id(), "Better body", "why not");
        documentService.approveDocument("approver", doc.id());
        changeRequestService.submit("submitter", doc.id(),
                new SubmitChangeRequest("Fix it", RecipientType.USER, userId("editor")));

        Map<String, Object> result = tools.call("author", "fetch_doc", Map.of("id", doc.id()));

        assertThat(result.get("title")).isEqualTo("Full doc");
        assertThat(result.get("content")).isEqualTo("Full body");
        assertThat(new java.util.ArrayList<Object>((java.util.Collection<?>) result.get("tags"))).containsExactly("java");
        assertThat(String.valueOf(result.get("status"))).isEqualTo(DocumentStatus.PUBLISHED.name());
        assertThat(((Number) result.get("currentVersion")).intValue())
                .isEqualTo(documentService.getDocument(SU, doc.id()).currentVersion());
        assertThat((List<?>) result.get("reviews")).hasSize(1);
        assertThat((List<?>) result.get("suggestions")).hasSize(1);
        assertThat((List<?>) result.get("changeRequests")).hasSize(1);
    }

    @Test
    @DisplayName("P4-4: fetch_doc of a document the caller cannot view is a not-found error")
    void shouldReportNotFound_whenDocumentNotViewable() {
        DocumentDto hidden = docWithTags("Secret", hiddenWs.id());

        assertThatThrownBy(() -> tools.call("reader", "fetch_doc", Map.of("id", hidden.id())))
                .isInstanceOf(McpToolException.class)
                .hasMessageContaining("not found");
    }

    // ---- P4-5

    @Test
    @DisplayName("P4-5: search_doc returns documents with all tags that the caller can access, and no others")
    void shouldSearchByTagsOverAccessibleDocuments_whenSearchDocCalled() {
        DocumentDto visible = docWithTags("Visible", openWs.id(), "java");
        docWithTags("Hidden", hiddenWs.id(), "java");
        docWithTags("Other tag", openWs.id(), "kotlin");

        List<Map<String, Object>> found = items(tools.call("reader", "search_doc", Map.of("tags", List.of("java"))));

        assertThat(found).extracting(d -> ((Number) d.get("id")).longValue()).containsExactly(visible.id());
    }

    @Test
    @DisplayName("P4-5: semantic search mode is refused with a clear message")
    void shouldExplainSemanticSearchUnsupported_whenModeIsSemantic() {
        assertThatThrownBy(() -> tools.call("reader", "search_doc", Map.of("tags", List.of("java"),
                "mode", "semantic")))
                .isInstanceOf(McpToolException.class)
                .hasMessageMatching("(?is).*semantic.*")
                .hasMessageMatching("(?is).*not supported.*");
    }
}
