package org.codekraken.doc4ai.doctype.exception;

public class DocumentTypeInUseException extends RuntimeException {

    public DocumentTypeInUseException(long id) {
        super("Document type " + id + " is used by documents");
    }
}
