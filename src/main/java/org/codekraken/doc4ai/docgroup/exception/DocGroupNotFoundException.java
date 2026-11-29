package org.codekraken.doc4ai.docgroup.exception;

public class DocGroupNotFoundException extends RuntimeException {

    public DocGroupNotFoundException(long id) {
        super("Doc group not found: " + id);
    }
}
