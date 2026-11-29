package org.codekraken.doc4ai.privategroup.exception;

public class PrivateGroupNotFoundException extends RuntimeException {

    public PrivateGroupNotFoundException(long id) {
        super("Private group not found: " + id);
    }
}
