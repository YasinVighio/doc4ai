package org.codekraken.doc4ai.user.dto;

/** Read-only view of a user for authentication and permission checks. */
public record UserAccount(long id, String username, String passwordHash, boolean active, boolean superUser) {
}
