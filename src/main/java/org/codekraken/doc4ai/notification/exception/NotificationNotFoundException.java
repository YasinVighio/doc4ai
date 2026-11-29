package org.codekraken.doc4ai.notification.exception;

public class NotificationNotFoundException extends RuntimeException {

    public NotificationNotFoundException(long id) {
        super("Notification " + id + " not found");
    }
}
