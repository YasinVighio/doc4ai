package org.codekraken.doc4ai.document;

import java.util.List;

import org.codekraken.doc4ai.document.domain.Suggestion;
import org.springframework.data.jpa.repository.JpaRepository;

interface SuggestionRepository extends JpaRepository<Suggestion, Long> {

    List<Suggestion> findByDocumentIdOrderByIdAsc(long documentId);
}
