package org.codekraken.doc4ai.changerequest.exception;

/** The chosen recipient or assignee may not update the document. */
public class InvalidRecipientException extends RuntimeException {

    public InvalidRecipientException(String message) {
        super(message);
    }
}
