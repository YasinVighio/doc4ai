package org.codekraken.doc4ai.document;

import java.util.List;

import org.codekraken.doc4ai.document.domain.DocumentReview;
import org.springframework.data.jpa.repository.JpaRepository;

interface DocumentReviewRepository extends JpaRepository<DocumentReview, Long> {

    List<DocumentReview> findByDocumentIdOrderByIdAsc(long documentId);
}
