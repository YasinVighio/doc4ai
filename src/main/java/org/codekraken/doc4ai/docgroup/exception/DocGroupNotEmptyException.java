package org.codekraken.doc4ai.docgroup.exception;

public class DocGroupNotEmptyException extends RuntimeException {

    public DocGroupNotEmptyException(long id) {
        super("Doc group " + id + " still contains documents");
    }
}
