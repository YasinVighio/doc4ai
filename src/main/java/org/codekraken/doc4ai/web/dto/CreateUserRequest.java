package org.codekraken.doc4ai.web.dto;

public record CreateUserRequest(String name, String username, String password) {

    /** Never prints the password. */
    @Override
    public String toString() {
        return "CreateUserRequest[name=" + name + ", username=" + username + ", ******]";
    }
}
