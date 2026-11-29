package org.codekraken.doc4ai.group.exception;

public class GroupHasMembersException extends RuntimeException {

    public GroupHasMembersException(String groupName, String fallbackGroupName) {
        super("Group '" + groupName + "' still has members and the group '" + fallbackGroupName
                + "' does not exist. Move the users to another group first.");
    }
}
