package org.codekraken.doc4ai.document.dto;

/** What the user may do with one document; used to show only the actions that would succeed. */
public record DocumentRights(boolean canEdit, boolean canMove, boolean canApprove, boolean canReject,
        boolean canAddSuggestion, boolean canSubmitChangeRequest, boolean canAssignChangeRequest,
        boolean canCompleteChangeRequest) {

    /** A private document is visible to its author only, who may edit and move it; it is never reviewed. */
    public static DocumentRights forPrivateOwner() {
        return new DocumentRights(true, true, false, false, false, false, false, false);
    }
}
