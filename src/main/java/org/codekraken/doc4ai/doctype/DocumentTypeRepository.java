package org.codekraken.doc4ai.doctype;

import org.codekraken.doc4ai.doctype.domain.DocumentType;
import org.springframework.data.jpa.repository.JpaRepository;

interface DocumentTypeRepository extends JpaRepository<DocumentType, Long> {
}
