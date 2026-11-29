package org.codekraken.doc4ai.web.error;

import java.util.Map;

import org.codekraken.doc4ai.changerequest.exception.ChangeRequestNotFoundException;
import org.codekraken.doc4ai.changerequest.exception.InvalidChangeRequestStateException;
import org.codekraken.doc4ai.changerequest.exception.InvalidRecipientException;
import org.codekraken.doc4ai.docgroup.exception.DocGroupNotEmptyException;
import org.codekraken.doc4ai.docgroup.exception.DocGroupNotFoundException;
import org.codekraken.doc4ai.doctype.exception.DocumentTypeInUseException;
import org.codekraken.doc4ai.doctype.exception.DocumentTypeNotFoundException;
import org.codekraken.doc4ai.document.exception.DocumentNotFoundException;
import org.codekraken.doc4ai.document.exception.InvalidDocumentStateException;
import org.codekraken.doc4ai.document.exception.SuggestionNotFoundException;
import org.codekraken.doc4ai.group.exception.GroupHasMembersException;
import org.codekraken.doc4ai.group.exception.GroupNotFoundException;
import org.codekraken.doc4ai.notification.exception.NotificationNotFoundException;
import org.codekraken.doc4ai.privategroup.exception.PrivateGroupNotFoundException;
import org.codekraken.doc4ai.token.exception.McpTokenNotFoundException;
import org.codekraken.doc4ai.user.exception.DuplicateUsernameException;
import org.codekraken.doc4ai.user.exception.SuperUserProtectedException;
import org.codekraken.doc4ai.user.exception.UserNotFoundException;
import org.codekraken.doc4ai.web.dto.ApiError;
import org.codekraken.doc4ai.workspace.exception.WorkspaceNotFoundException;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.ErrorResponse;

/** One place that decides which HTTP status and message an exception gets, for REST and for pages. */
final class ErrorMapper {

    static final String UNEXPECTED_MESSAGE = "Unexpected error";

    private static final Map<Class<? extends Exception>, HttpStatus> STATUSES = Map.ofEntries(
            Map.entry(DocumentNotFoundException.class, HttpStatus.NOT_FOUND),
            Map.entry(DocGroupNotFoundException.class, HttpStatus.NOT_FOUND),
            Map.entry(DocumentTypeNotFoundException.class, HttpStatus.NOT_FOUND),
            Map.entry(WorkspaceNotFoundException.class, HttpStatus.NOT_FOUND),
            Map.entry(GroupNotFoundException.class, HttpStatus.NOT_FOUND),
            Map.entry(UserNotFoundException.class, HttpStatus.NOT_FOUND),
            Map.entry(PrivateGroupNotFoundException.class, HttpStatus.NOT_FOUND),
            Map.entry(McpTokenNotFoundException.class, HttpStatus.NOT_FOUND),
            Map.entry(NotificationNotFoundException.class, HttpStatus.NOT_FOUND),
            Map.entry(SuggestionNotFoundException.class, HttpStatus.NOT_FOUND),
            Map.entry(ChangeRequestNotFoundException.class, HttpStatus.NOT_FOUND),
            Map.entry(DocumentTypeInUseException.class, HttpStatus.CONFLICT),
            Map.entry(DocGroupNotEmptyException.class, HttpStatus.CONFLICT),
            Map.entry(GroupHasMembersException.class, HttpStatus.CONFLICT),
            Map.entry(DuplicateUsernameException.class, HttpStatus.CONFLICT),
            Map.entry(InvalidDocumentStateException.class, HttpStatus.CONFLICT),
            Map.entry(InvalidChangeRequestStateException.class, HttpStatus.CONFLICT),
            Map.entry(SuperUserProtectedException.class, HttpStatus.CONFLICT),
            Map.entry(IllegalArgumentException.class, HttpStatus.BAD_REQUEST),
            Map.entry(InvalidRecipientException.class, HttpStatus.BAD_REQUEST),
            Map.entry(AccessDeniedException.class, HttpStatus.FORBIDDEN));

    private ErrorMapper() {
    }

    static ApiError map(Exception exception) {
        if (exception instanceof HttpMessageNotReadableException) {
            return of(HttpStatus.BAD_REQUEST, "Malformed request body");
        }
        if (exception instanceof TypeMismatchException) {
            return of(HttpStatus.BAD_REQUEST, "Invalid parameter value");
        }
        if (exception instanceof ErrorResponse response) {
            HttpStatus status = HttpStatus.valueOf(response.getStatusCode().value());
            return of(status, status.getReasonPhrase());
        }

        for (Map.Entry<Class<? extends Exception>, HttpStatus> entry : STATUSES.entrySet()) {
            if (entry.getKey().isInstance(exception)) {
                return of(entry.getValue(), exception.getMessage());
            }
        }

        return of(HttpStatus.INTERNAL_SERVER_ERROR, UNEXPECTED_MESSAGE);
    }

    private static ApiError of(HttpStatus status, String message) {
        return new ApiError(status.value(), status.getReasonPhrase(), message);
    }
}
