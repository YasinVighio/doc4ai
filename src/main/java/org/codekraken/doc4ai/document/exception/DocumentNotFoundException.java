package org.codekraken.doc4ai.document.exception;

/** Also used when the document exists but the user may not see it, so existence is not leaked. */
public class DocumentNotFoundException extends RuntimeException {

    public DocumentNotFoundException(long id) {
        super("Document not found: " + id);
    }

    public DocumentNotFoundException(String message) {
        super(message);
    }
}
