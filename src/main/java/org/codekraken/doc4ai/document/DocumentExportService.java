package org.codekraken.doc4ai.document;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.codekraken.doc4ai.document.domain.DocumentReview;
import org.codekraken.doc4ai.document.domain.ReviewDecision;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.document.dto.ExportFile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import tools.jackson.databind.json.JsonMapper;

@Service
@RequiredArgsConstructor
public class DocumentExportService {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final DocumentService documentService;
    private final DocumentReviewRepository reviews;

    @Transactional(readOnly = true)
    public ExportFile exportContent(String actor, long id) {
        DocumentDto document = documentService.getDocument(actor, id);
        return new ExportFile(document.title() + ".md", "text/markdown; charset=UTF-8", contentBytes(document));
    }

    @Transactional(readOnly = true)
    public ExportFile exportComplete(String actor, long id) {
        DocumentDto document = documentService.getDocument(actor, id);
        try (ByteArrayOutputStream out = new ByteArrayOutputStream();
                ZipOutputStream zip = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
            addEntry(zip, "metadata.json", JSON.writeValueAsBytes(metadata(document)));
            addEntry(zip, "content.md", contentBytes(document));
            zip.finish();
            return new ExportFile(document.title() + ".zip", "application/zip", out.toByteArray());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Map<String, Object> metadata(DocumentDto document) {
        List<DocumentReview> history = reviews.findByDocumentIdOrderByIdAsc(document.id());
        String approver = history.stream().filter(review -> review.getDecision() == ReviewDecision.APPROVED)
                .map(DocumentReview::getReviewer).reduce((first, second) -> second).orElse(null);
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("version", document.currentVersion());
        metadata.put("creator", document.authorUsername());
        metadata.put("approver", approver);
        metadata.put("reviewers", history.stream().map(DocumentReview::getReviewer).distinct().toList());
        metadata.put("title", document.title());
        metadata.put("documentType", document.documentTypeName());
        metadata.put("tags", document.tags().stream().sorted().toList());
        metadata.put("status", document.status().name());
        return metadata;
    }

    private static byte[] contentBytes(DocumentDto document) {
        return (document.content() == null ? "" : document.content()).getBytes(StandardCharsets.UTF_8);
    }

    private static void addEntry(ZipOutputStream zip, String name, byte[] bytes) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(bytes);
        zip.closeEntry();
    }
}
