package org.codekraken.doc4ai.doctype.exception;

public class DocumentTypeNotFoundException extends RuntimeException {

    public DocumentTypeNotFoundException(long id) {
        super("Document type not found: " + id);
    }
}
