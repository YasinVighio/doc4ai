package org.codekraken.doc4ai.web.dto;

public record PasswordRequest(String password) {

    /** Never prints the password. */
    @Override
    public String toString() {
        return "PasswordRequest[******]";
    }
}
