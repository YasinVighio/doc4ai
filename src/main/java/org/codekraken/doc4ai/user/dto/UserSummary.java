package org.codekraken.doc4ai.user.dto;

public record UserSummary(long id, String name, String username, boolean active, boolean superUser) {
}
