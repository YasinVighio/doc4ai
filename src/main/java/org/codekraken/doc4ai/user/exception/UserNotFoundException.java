package org.codekraken.doc4ai.user.exception;

public class UserNotFoundException extends RuntimeException {

    public UserNotFoundException(long userId) {
        super("User not found: " + userId);
    }
}
