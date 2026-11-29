package org.codekraken.doc4ai.document;

import java.util.List;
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

    /** Documents the actor may view that carry all given tags. */
    @Transactional(readOnly = true)
    public List<DocumentDto> searchByTags(String actor, Set<String> tags) {
        Set<String> wanted = TagUtil.normalise(tags);
        return documentService.listAccessibleDocuments(actor).stream()
                .filter(document -> document.tags().containsAll(wanted))
                .toList();
    }
}
