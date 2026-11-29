package org.codekraken.doc4ai.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.codekraken.doc4ai.Phase3TestSupport;
import org.codekraken.doc4ai.document.dto.CreateDocumentRequest;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.document.dto.ExportFile;
import org.codekraken.doc4ai.document.exception.DocumentNotFoundException;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.workspace.domain.PublishingMode;
import org.codekraken.doc4ai.workspace.dto.WorkspaceDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class DocumentExportTests extends Phase3TestSupport {

    private static final String MERMAID_CONTENT = "# Guide\n\n```mermaid\ngraph TD; A-->B;\n```\n\nÜber café";

    @Autowired
    private DocumentExportService exportService;

    private DocumentDto published;

    @BeforeEach
    void setUp() {
        long typeId = docType().id();
        WorkspaceDto ws = workspace(PublishingMode.APPROVAL);
        allow("author", Scope.workspace(ws.id()), "DOCUMENT", "CREATE", "UPDATE", "VIEW");
        allow("approver", Scope.workspace(ws.id()), "DOCUMENT", "APPROVE", "REJECT", "VIEW");
        userWithoutGrants("outsider");
        DocumentDto created = documentService.createDocument("author", new CreateDocumentRequest("Guide", typeId,
                MERMAID_CONTENT, Set.of("java", "spring"), inWorkspace(ws.id())));
        published = documentService.approveDocument("approver", created.id());
    }

    @Test
    @DisplayName("P3-10: content export returns the original Markdown including Mermaid as .md bytes")
    void shouldReturnMarkdownBytes_whenContentExported() {
        ExportFile file = exportService.exportContent("author", published.id());

        assertThat(file.filename()).isEqualTo("Guide.md");
        assertThat(new String(file.bytes(), StandardCharsets.UTF_8)).isEqualTo(MERMAID_CONTENT);
    }

    @Test
    @DisplayName("P3-10: content export of a document the user cannot view is not found")
    void shouldRefuseContentExport_whenUserCannotView() {
        assertThatThrownBy(() -> exportService.exportContent("outsider", published.id()))
                .isInstanceOf(DocumentNotFoundException.class);
    }

    @Test
    @DisplayName("P3-10: content export of a missing document is not found")
    void shouldRefuseContentExport_whenDocumentDoesNotExist() {
        assertThatThrownBy(() -> exportService.exportContent("author", 987654L))
                .isInstanceOf(DocumentNotFoundException.class);
    }

    @Test
    @DisplayName("P3-11: complete export is a ZIP named after the title with metadata.json and content.md")
    void shouldContainMetadataAndContent_whenCompleteExported() throws IOException {
        ExportFile file = exportService.exportComplete("author", published.id());

        Map<String, byte[]> entries = unzip(file.bytes());

        assertThat(file.filename()).isEqualTo("Guide.zip");
        assertThat(entries).containsOnlyKeys("metadata.json", "content.md");
        assertThat(new String(entries.get("content.md"), StandardCharsets.UTF_8)).isEqualTo(MERMAID_CONTENT);
    }

    @Test
    @DisplayName("P3-11: metadata.json carries version, people, title, type, tags and status")
    void shouldDescribeDocument_whenCompleteExported() throws IOException {
        ExportFile file = exportService.exportComplete("author", published.id());

        JsonNode metadata = JsonMapper.builder().build().readTree(unzip(file.bytes()).get("metadata.json"));

        assertThat(metadata.get("version").asInt()).isEqualTo(1);
        assertThat(metadata.get("creator").asText()).isEqualTo("author");
        assertThat(metadata.get("approver").asText()).isEqualTo("approver");
        assertThat(texts(metadata.get("reviewers"))).containsExactly("approver");
        assertThat(metadata.get("title").asText()).isEqualTo("Guide");
        assertThat(metadata.get("documentType").asText()).isEqualTo("Guide");
        assertThat(texts(metadata.get("tags"))).containsExactlyInAnyOrder("java", "spring");
        assertThat(metadata.get("status").asText()).isEqualTo("PUBLISHED");
    }

    @Test
    @DisplayName("P3-11: complete export of a document the user cannot view is not found")
    void shouldRefuseCompleteExport_whenUserCannotView() {
        assertThatThrownBy(() -> exportService.exportComplete("outsider", published.id()))
                .isInstanceOf(DocumentNotFoundException.class);
    }

    private Map<String, byte[]> unzip(byte[] zipBytes) throws IOException {
        Map<String, byte[]> entries = new HashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
            ZipEntry entry = zip.getNextEntry();
            while (entry != null) {
                entries.put(entry.getName(), zip.readAllBytes());
                entry = zip.getNextEntry();
            }
        }
        return entries;
    }

    private List<String> texts(JsonNode array) {
        return array.valueStream().map(JsonNode::asText).toList();
    }
}
