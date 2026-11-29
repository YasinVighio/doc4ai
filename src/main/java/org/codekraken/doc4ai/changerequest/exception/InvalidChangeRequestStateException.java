package org.codekraken.doc4ai.changerequest.exception;

public class InvalidChangeRequestStateException extends RuntimeException {

    public InvalidChangeRequestStateException(long id) {
        super("Change request " + id + " is already completed");
    }
}
