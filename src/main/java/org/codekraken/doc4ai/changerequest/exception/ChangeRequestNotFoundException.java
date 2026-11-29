package org.codekraken.doc4ai.changerequest.exception;

public class ChangeRequestNotFoundException extends RuntimeException {

    public ChangeRequestNotFoundException(long id) {
        super("Change request not found: " + id);
    }
}
