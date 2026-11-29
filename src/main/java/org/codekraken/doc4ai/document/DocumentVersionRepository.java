package org.codekraken.doc4ai.document;

import java.util.List;

import org.codekraken.doc4ai.document.domain.DocumentVersion;
import org.springframework.data.jpa.repository.JpaRepository;

interface DocumentVersionRepository extends JpaRepository<DocumentVersion, Long> {

    List<DocumentVersion> findByDocumentIdOrderByVersionNumberAsc(long documentId);

    java.util.Optional<DocumentVersion> findByDocumentIdAndVersionNumber(long documentId, int versionNumber);
}
