package org.codekraken.doc4ai.document.exception;

public class SuggestionNotFoundException extends RuntimeException {

    public SuggestionNotFoundException(long id) {
        super("Suggestion not found: " + id);
    }
}
