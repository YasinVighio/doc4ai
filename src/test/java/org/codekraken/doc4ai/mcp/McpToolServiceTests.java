package org.codekraken.doc4ai.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.codekraken.doc4ai.Phase3TestSupport;
import org.codekraken.doc4ai.changerequest.domain.RecipientType;
import org.codekraken.doc4ai.changerequest.dto.SubmitChangeRequest;
import org.codekraken.doc4ai.docgroup.dto.DocGroupDto;
import org.codekraken.doc4ai.docgroup.dto.DocGroupRequest;
import org.codekraken.doc4ai.document.domain.DocumentStatus;
import org.codekraken.doc4ai.document.dto.CreateDocumentRequest;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.doctype.dto.DocumentTypeDto;
import org.codekraken.doc4ai.mcp.exception.McpToolException;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.workspace.domain.PublishingMode;
import org.codekraken.doc4ai.workspace.dto.WorkspaceDto;
import org.codekraken.doc4ai.workspace.dto.WorkspaceRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class McpToolServiceTests extends Phase3TestSupport {

    private static final Set<String> EXPECTED_TOOLS = Set.of("create_doc", "fetch_doc", "update_doc", "search_doc",
            "fetch_workspace", "fetch_doc_group", "fetch_doc_type");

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
    @DisplayName("P4-2: exactly the specified tools exist and none can delete anything")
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
    @DisplayName("P4-3: fetch_workspace finds by part of the name, lists all without a name, and shows only viewable ones")
    void shouldFindViewableWorkspacesByName_whenFetchWorkspaceCalled() {
        WorkspaceDto named = workspaceService.createWorkspace(SU, new WorkspaceRequest("Engineering Handbook", "d",
                PublishingMode.DIRECT));
        allow("reader", Scope.workspace(named.id()), "WORKSPACE", "VIEW");

        assertThat(items(tools.call("reader", "fetch_workspace", Map.of("name", "handbook"))))
                .extracting(w -> ((Number) w.get("id")).longValue()).containsExactly(named.id());
        assertThat(items(tools.call("reader", "fetch_workspace", Map.of())))
                .extracting(w -> ((Number) w.get("id")).longValue())
                .containsExactlyInAnyOrder(openWs.id(), named.id());
        assertThat(items(tools.call("outsider", "fetch_workspace", Map.of()))).isEmpty();
    }

    @Test
    @DisplayName("fetch_doc_type finds by part of the name, lists all without a name, and needs view permission")
    void shouldFetchDocumentTypesByName() {
        assertThat(items(tools.call(SU, "fetch_doc_type", Map.of("name", type.name().substring(1, 3).toUpperCase()))))
                .extracting(item -> item.get("id")).contains(type.id());
        assertThat(items(tools.call(SU, "fetch_doc_type", Map.of()))).extracting(item -> item.get("id"))
                .contains(type.id());
        assertThat(items(tools.call(SU, "fetch_doc_type", Map.of("name", "no-such-type")))).isEmpty();
        assertThatThrownBy(() -> tools.call("outsider", "fetch_doc_type", Map.of()))
                .isInstanceOf(McpToolException.class);
    }

    @Test
    @DisplayName("P4-3: fetch_doc_group finds by part of the name and lists all without a name")
    void shouldFindDocGroupsByName_whenFetchDocGroupCalled() {
        docGroupService.createDocGroup(SU, openWs.id(), new DocGroupRequest("Team Alpha", "d", null));
        docGroupService.createDocGroup(SU, openWs.id(), new DocGroupRequest("Team Beta", "d", null));

        assertThat(items(tools.call(SU, "fetch_doc_group", Map.of("name", "alp"))))
                .extracting(g -> g.get("name")).containsExactly("Team Alpha");
        assertThat(items(tools.call(SU, "fetch_doc_group", Map.of())))
                .extracting(g -> g.get("name")).containsExactlyInAnyOrder("Team Alpha", "Team Beta");
    }

    @Test
    @DisplayName("P4-3: fetch_doc without id lists accessible documents, optionally filtered by part of the title")
    void shouldListDocumentsByTitle_whenFetchDocCalledWithoutId() {
        DocumentDto guide = docWithTags("Coding Guide", openWs.id());
        docWithTags("Release Notes", openWs.id());
        docWithTags("Coding Guide Hidden", hiddenWs.id());

        assertThat(items(tools.call("reader", "fetch_doc", Map.of("title", "guide"))))
                .extracting(d -> ((Number) d.get("id")).longValue()).containsExactly(guide.id());
        assertThat(items(tools.call("reader", "fetch_doc", Map.of()))).hasSize(2);
    }

    @Test
    @DisplayName("P4-3: update_doc changes only the given fields")
    void shouldKeepOtherFields_whenUpdateDocGetsOnlyTitle() {
        DocumentDto doc = docWithTags("Old", openWs.id(), "java");

        tools.call("author", "update_doc", Map.of("id", doc.id(), "title", "New"));

        DocumentDto stored = documentService.getDocument(SU, doc.id());
        assertThat(stored.title()).isEqualTo("New");
        assertThat(stored.content()).isEqualTo(ORIGINAL);
        assertThat(stored.tags()).containsExactly("java");
    }

    @Test
    @DisplayName("P4-3: update_doc moves a document into a doc group when a destination is given")
    void shouldMoveDocument_whenUpdateDocGetsDestination() {
        DocumentDto doc = docWithTags("Movable", openWs.id());
        DocGroupDto group = docGroupService.createDocGroup(SU, openWs.id(), new DocGroupRequest("Target", "d", null));
        allow("author", Scope.docGroup(group.id()), "DOCUMENT", "CREATE", "UPDATE", "VIEW");

        tools.call("author", "update_doc", Map.of("id", doc.id(), "destinationType", "DOC_GROUP",
                "destinationId", group.id()));

        assertThat(documentService.getDocument(SU, doc.id()).destination().id()).isEqualTo(group.id());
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
    @DisplayName("P4-5: search_doc matches title, content or tags by part of the text, only among accessible documents")
    void shouldSearchAccessibleDocuments_whenSearchDocCalled() {
        DocumentDto byTitle = docWithTags("Spring Guide", openWs.id());
        DocumentDto byTag = docWithTags("Unrelated", openWs.id(), "springboot");
        docWithTags("Hidden spring", hiddenWs.id());
        docWithTags("Other", openWs.id(), "kotlin");

        List<Map<String, Object>> found = items(tools.call("reader", "search_doc", Map.of("query", "SPRING")));

        assertThat(found).extracting(d -> ((Number) d.get("id")).longValue())
                .containsExactlyInAnyOrder(byTitle.id(), byTag.id());
    }
}
