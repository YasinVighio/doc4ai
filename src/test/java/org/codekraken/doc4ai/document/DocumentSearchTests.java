package org.codekraken.doc4ai.document;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;

import org.codekraken.doc4ai.Phase3TestSupport;
import org.codekraken.doc4ai.document.dto.CreateDocumentRequest;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.doctype.dto.DocumentTypeDto;
import org.codekraken.doc4ai.security.dto.Scope;
import org.codekraken.doc4ai.workspace.domain.PublishingMode;
import org.codekraken.doc4ai.workspace.dto.WorkspaceDto;
import org.codekraken.doc4ai.workspace.dto.WorkspaceRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class DocumentSearchTests extends Phase3TestSupport {

    @Autowired
    private DocumentSearchService searchService;

    private DocumentTypeDto type;
    private DocumentDto javaAndSpring;
    private DocumentDto javaOnly;
    private DocumentDto springOnly;
    private DocumentDto hiddenJava;
    private DocumentDto privateJava;

    @BeforeEach
    void setUp() {
        type = docType();
        WorkspaceDto visible = workspace(PublishingMode.DIRECT);
        WorkspaceDto hidden = workspaceService.createWorkspace(SU,
                new WorkspaceRequest("Hidden", "desc", PublishingMode.DIRECT));
        allow("reader", Scope.workspace(visible.id()), "DOCUMENT", "VIEW");
        allow("writer", Scope.workspace(visible.id()), "DOCUMENT", "CREATE", "VIEW");
        allow("writer", Scope.workspace(hidden.id()), "DOCUMENT", "CREATE", "VIEW");
        allow("owner", Scope.global(), "NONE");
        userWithoutGrants("outsider");

        javaAndSpring = create("writer", "Java and Spring", visible.id(), Set.of("java", "spring"));
        javaOnly = create("writer", "Java only", visible.id(), Set.of("java"));
        springOnly = create("writer", "Spring only", visible.id(), Set.of("spring"));
        hiddenJava = create("writer", "Hidden java", hidden.id(), Set.of("java"));
        privateJava = documentService.createDocument("owner", new CreateDocumentRequest("Private java", type.id(),
                ORIGINAL, Set.of("java"), privateRoot()));
    }

    private DocumentDto create(String actor, String title, long workspaceId, Set<String> tags) {
        return documentService.createDocument(actor, new CreateDocumentRequest(title, type.id(), ORIGINAL, tags,
                inWorkspace(workspaceId)));
    }

    @Test
    @DisplayName("P3-8: search returns only documents that carry all given tags")
    void shouldReturnDocumentsWithAllTags_whenSearchingByTwoTags() {
        assertThat(searchService.searchByTags("reader", Set.of("java", "spring")))
                .extracting(DocumentDto::id)
                .containsExactly(javaAndSpring.id());
    }

    @Test
    @DisplayName("P3-8: search with one tag returns every viewable document with that tag")
    void shouldReturnAllViewableMatches_whenSearchingByOneTag() {
        assertThat(searchService.searchByTags("reader", Set.of("java")))
                .extracting(DocumentDto::id)
                .containsExactlyInAnyOrder(javaAndSpring.id(), javaOnly.id());
    }

    @Test
    @DisplayName("P3-8: search tags are trimmed and lower-cased before matching")
    void shouldNormaliseTags_whenSearching() {
        assertThat(searchService.searchByTags("reader", Set.of("  SPRING ")))
                .extracting(DocumentDto::id)
                .containsExactlyInAnyOrder(javaAndSpring.id(), springOnly.id());
    }

    @Test
    @DisplayName("P3-8: a tag nobody uses returns nothing")
    void shouldReturnNothing_whenNoDocumentHasTag() {
        assertThat(searchService.searchByTags("reader", Set.of("java", "kotlin"))).isEmpty();
    }

    @Test
    @DisplayName("P3-9: documents in workspaces the user cannot view are not revealed")
    void shouldNotRevealDocument_whenUserCannotViewWorkspace() {
        assertThat(searchService.searchByTags("reader", Set.of("java")))
                .extracting(DocumentDto::id)
                .doesNotContain(hiddenJava.id());
        assertThat(searchService.searchByTags("writer", Set.of("java")))
                .extracting(DocumentDto::id)
                .contains(hiddenJava.id());
    }

    @Test
    @DisplayName("P3-9: another user's private documents are not revealed")
    void shouldNotRevealPrivateDocument_whenSearchingAsOtherUser() {
        assertThat(searchService.searchByTags("reader", Set.of("java")))
                .extracting(DocumentDto::id)
                .doesNotContain(privateJava.id());
        assertThat(searchService.searchByTags("owner", Set.of("java")))
                .extracting(DocumentDto::id)
                .containsExactly(privateJava.id());
    }

    @Test
    @DisplayName("P3-9: a user without any view permission finds nothing")
    void shouldReturnNothing_whenUserHasNoViewPermission() {
        assertThat(searchService.searchByTags("outsider", Set.of("java"))).isEmpty();
    }
}
