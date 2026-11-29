package org.codekraken.doc4ai.security.dto;

import org.codekraken.doc4ai.security.domain.ScopeType;

/** Where a permission is checked or granted: everywhere, in one workspace or in one doc group. */
public record Scope(ScopeType type, long id) {

    public static Scope global() {
        return new Scope(ScopeType.GLOBAL, 0);
    }

    public static Scope workspace(long id) {
        return new Scope(ScopeType.WORKSPACE, id);
    }

    public static Scope docGroup(long id) {
        return new Scope(ScopeType.DOC_GROUP, id);
    }

    public String asText() {
        return type == ScopeType.GLOBAL ? "GLOBAL" : type + ":" + id;
    }
}
