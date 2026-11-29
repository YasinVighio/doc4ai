package org.codekraken.doc4ai.workspace.exception;

public class WorkspaceNotFoundException extends RuntimeException {

    public WorkspaceNotFoundException(long id) {
        super("Workspace not found: " + id);
    }
}
