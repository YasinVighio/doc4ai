package org.codekraken.doc4ai.document;

import java.time.Instant;
import java.util.List;

import org.codekraken.doc4ai.document.domain.DestinationType;
import org.codekraken.doc4ai.document.domain.Document;
import org.codekraken.doc4ai.document.domain.DocumentStatus;
import org.codekraken.doc4ai.document.domain.RejectionDisposition;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface DocumentRepository extends JpaRepository<Document, Long> {

    List<Document> findAllByOrderByIdAsc();

    /** Everything except other users' private documents, which can never be visible to this author. */
    @Query("select d from Document d where d.status <> org.codekraken.doc4ai.document.domain.DocumentStatus.PRIVATE "
            + "or d.authorId = :authorId order by d.id")
    List<Document> findCandidatesVisibleTo(@Param("authorId") long authorId);

    List<Document> findByDestinationTypeAndDestinationIdOrderByIdAsc(DestinationType type, Long destinationId);

    List<Document> findByDestinationTypeAndAuthorIdOrderByIdAsc(DestinationType type, Long authorId);

    List<Document> findByStatusAndAuthorId(DocumentStatus status, Long authorId);

    List<Document> findByAuthorId(Long authorId);

    List<Document> findByStatusAndRejectionDispositionAndRejectedAtLessThanEqual(DocumentStatus status,
            RejectionDisposition disposition, Instant rejectedAt);

    boolean existsByDestinationTypeAndDestinationId(DestinationType type, Long destinationId);

    boolean existsByDocumentTypeIdOrStagedDocumentTypeId(long documentTypeId, Long stagedDocumentTypeId);
}
