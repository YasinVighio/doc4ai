package org.codekraken.doc4ai.token.dto;

import java.time.Instant;

/** The raw secret is only available here, at creation time. */
public record CreatedToken(long id, String name, String secret, Instant expiresAt) {

    @Override
    public String toString() {
        return "CreatedToken[id=" + id + ", name=" + name + ", expiresAt=" + expiresAt + "]";
    }
}
