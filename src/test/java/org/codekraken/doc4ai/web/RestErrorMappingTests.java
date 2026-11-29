package org.codekraken.doc4ai.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.doctype.dto.DocumentTypeDto;
import org.codekraken.doc4ai.notification.NotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.workspace.domain.PublishingMode;
import org.codekraken.doc4ai.workspace.dto.WorkspaceDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.MvcResult;

/** P4-21 (error mapping) and P4-22 (same permissions as the services). */
class RestErrorMappingTests extends WebTestSupport {

    private DocumentTypeDto type;
    private WorkspaceDto ws;
    private DocumentDto doc;

    @Autowired
    private NotificationService notificationService;

    @BeforeEach
    void setUp() {
        type = docType();
        ws = workspace(PublishingMode.DIRECT);
        allow("author", Scope.workspace(ws.id()), "DOCUMENT", "CREATE", "UPDATE", "VIEW", "DELETE");
        allow("reader", Scope.workspace(ws.id()), "DOCUMENT", "VIEW");
        userWithoutGrants("outsider");
        doc = createDoc("author", type.id(), inWorkspace(ws.id()), "Guarded");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/workspaces", "/api/document-types", "/api/documents", "/api/private-groups",
            "/api/tokens", "/api/notifications", "/api/notifications/unread-count", "/api/search?tags=a",
            "/api/users/search?q=a"})
    @DisplayName("P4-21: an unauthenticated request to a REST endpoint is 401 JSON, not a login redirect")
    void shouldReturn401Json_whenUnauthenticated(String path) throws Exception {
        mvc.perform(get(path))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("P4-21: an unauthenticated write is 401")
    void shouldReturn401_whenUnauthenticatedWrite() throws Exception {
        mvc.perform(post("/api/workspaces").with(csrf()).contentType(JSON)
                .content("{\"name\":\"X\",\"description\":\"d\",\"publishingMode\":\"DIRECT\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("P4-21: a missing document is 404 with an error body {status,error,message}")
    void shouldReturn404Json_whenDocumentMissing() throws Exception {
        mvc.perform(get("/api/documents/999999").with(asUser("author")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").isNotEmpty())
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    @DisplayName("P4-21 / P4-22: a document the user cannot view is 404, indistinguishable from a missing one")
    void shouldReturn404_whenDocumentHiddenFromUser() throws Exception {
        MvcResult hidden = mvc.perform(get("/api/documents/" + doc.id()).with(asUser("outsider")))
                .andExpect(status().isNotFound())
                .andReturn();
        MvcResult missing = mvc.perform(get("/api/documents/999999").with(asUser("outsider")))
                .andExpect(status().isNotFound())
                .andReturn();

        String hiddenMessage = com.jayway.jsonpath.JsonPath.read(hidden.getResponse().getContentAsString(),
                "$.message");
        String missingMessage = com.jayway.jsonpath.JsonPath.read(missing.getResponse().getContentAsString(),
                "$.message");
        assertThat(hiddenMessage.replace(String.valueOf(doc.id()), "N"))
                .isEqualTo(missingMessage.replace("999999", "N"));
    }

    @Test
    @DisplayName("P4-22: a viewer without UPDATE cannot change a document (403)")
    void shouldReturn403_whenUpdateNotPermitted() throws Exception {
        mvc.perform(put("/api/documents/" + doc.id()).with(asUser("reader")).with(csrf()).contentType(JSON)
                .content("{\"title\":\"Hacked\",\"documentTypeId\":%d,\"content\":\"x\",\"tags\":[]}"
                        .formatted(type.id())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        assertThat(documentService.getDocument("author", doc.id()).title()).isEqualTo("Guarded");
    }

    @Test
    @DisplayName("P4-22: a viewer without DELETE cannot delete a document (403) and it stays")
    void shouldReturn403_whenDeleteNotPermitted() throws Exception {
        mvc.perform(delete("/api/documents/" + doc.id()).with(asUser("reader")).with(csrf()))
                .andExpect(status().isForbidden());

        assertThat(documentService.findDocument("author", doc.id())).isPresent();
    }

    @Test
    @DisplayName("P4-22: a user without CREATE cannot create a document in the workspace (403)")
    void shouldReturn403_whenCreateNotPermitted() throws Exception {
        mvc.perform(post("/api/documents").with(asUser("reader")).with(csrf()).contentType(JSON)
                .content("{\"title\":\"T\",\"documentTypeId\":%d,\"content\":\"c\",\"tags\":[],"
                        .formatted(type.id())
                        + "\"destination\":{\"type\":\"WORKSPACE\",\"id\":%d}}".formatted(ws.id())))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("P4-22: a regular user cannot create workspaces (403)")
    void shouldReturn403_whenCreatingWorkspaceWithoutPermission() throws Exception {
        mvc.perform(post("/api/workspaces").with(asUser("outsider")).with(csrf()).contentType(JSON)
                .content("{\"name\":\"Nope\",\"description\":\"d\",\"publishingMode\":\"DIRECT\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("P4-22: the list of documents only contains documents the user may view")
    void shouldListOnlyViewableDocuments() throws Exception {
        mvc.perform(get("/api/documents").with(asUser("outsider")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("P4-22: a user cannot read another user's notifications by id")
    void shouldReturn404_whenMarkingForeignNotificationRead() throws Exception {
        notificationService.notifyUser(userId("author"),
                org.codekraken.doc4ai.notification.domain.NotificationType.DOCUMENT_APPROVED, null, "private msg");
        long id = notificationService.list("author").get(0).id();

        mvc.perform(post("/api/notifications/" + id + "/read").with(asUser("outsider")).with(csrf()))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/notifications").with(asUser("outsider")))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("P4-21: a blank workspace name is a validation error (400 or 422) with the error body")
    void shouldReturn4xxValidation_whenNameBlank() throws Exception {
        mvc.perform(post("/api/workspaces").with(asSuperUser()).with(csrf()).contentType(JSON)
                .content("{\"name\":\"  \",\"description\":\"d\",\"publishingMode\":\"DIRECT\"}"))
                .andExpect(status().is(org.hamcrest.Matchers.anyOf(org.hamcrest.Matchers.is(400),
                        org.hamcrest.Matchers.is(422))))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    @DisplayName("P4-21: malformed JSON is a 400")
    void shouldReturn400_whenJsonMalformed() throws Exception {
        mvc.perform(post("/api/workspaces").with(asSuperUser()).with(csrf()).contentType(JSON).content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("P4-21: deleting a document type that is in use is a 409 conflict")
    void shouldReturn409_whenDocumentTypeInUse() throws Exception {
        mvc.perform(delete("/api/document-types/" + type.id()).with(asSuperUser()).with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @DisplayName("P4-21: error responses never contain a stack trace or exception class names")
    void shouldNotExposeStackTrace_whenErrorOccurs() throws Exception {
        MvcResult result = mvc.perform(get("/api/documents/999999").with(asUser("author"))).andReturn();

        String body = result.getResponse().getContentAsString();
        assertThat(body).doesNotContain("Exception").doesNotContain("at org.").doesNotContain("trace");
    }

    @Test
    @DisplayName("P4-20 / P4-21: a browser-style write without a CSRF token is refused (403) and changes nothing")
    void shouldReturn403_whenCsrfTokenMissing() throws Exception {
        mvc.perform(post("/api/workspaces").with(asSuperUser()).contentType(JSON)
                .content("{\"name\":\"NoCsrf\",\"description\":\"d\",\"publishingMode\":\"DIRECT\"}"))
                .andExpect(status().isForbidden());

        assertThat(jdbc.queryForObject("select count(*) from workspace where name = 'NoCsrf'", Integer.class))
                .isZero();
    }
}
