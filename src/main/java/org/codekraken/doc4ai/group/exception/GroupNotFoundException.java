package org.codekraken.doc4ai.group.exception;

public class GroupNotFoundException extends RuntimeException {

    public GroupNotFoundException(long groupId) {
        super("Group not found: " + groupId);
    }
}
