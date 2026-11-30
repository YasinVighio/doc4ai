package org.codekraken.doc4ai.document;

import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.document.util.TagUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class DocumentSearchService {

    private final DocumentService documentService;

    /** Documents the actor may view whose title, content or any tag contains the text, ignoring case. */
    @Transactional(readOnly = true)
    public List<DocumentDto> search(String actor, String text) {
        String wanted = text.strip().toLowerCase(Locale.ROOT);
        return documentService.listAccessibleDocuments(actor).stream()
                .filter(document -> matches(document, wanted))
                .toList();
    }

    /** Documents the actor may view that carry all given tags. */
    @Transactional(readOnly = true)
    public List<DocumentDto> searchByTags(String actor, Set<String> tags) {
        Set<String> wanted = TagUtil.normalise(tags);
        return documentService.listAccessibleDocuments(actor).stream()
                .filter(document -> document.tags().containsAll(wanted))
                .toList();
    }

    private static boolean matches(DocumentDto document, String wanted) {
        return contains(document.title(), wanted)
                || contains(document.content(), wanted)
                || document.tags().stream().anyMatch(tag -> contains(tag, wanted));
    }

    private static boolean contains(String value, String wanted) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(wanted);
    }
}
