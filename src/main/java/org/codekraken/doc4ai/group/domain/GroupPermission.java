package org.codekraken.doc4ai.group.domain;

import org.codekraken.doc4ai.security.domain.ScopeType;
import org.codekraken.doc4ai.security.dto.Scope;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public record GroupPermission(@Column(name = "entity", nullable = false) String entity,
        @Column(name = "action", nullable = false) String action,
        @Column(name = "scope_type", nullable = false) String scopeType,
        @Column(name = "scope_id", nullable = false) long scopeId) {

    public static GroupPermission of(String entity, String action, Scope scope) {
        return new GroupPermission(entity, action, scope.type().name(), scope.id());
    }

    /** Text form; scoped grants carry their scope, global grants are plain {@code ENTITY:ACTION}. */
    public String asText() {
        String base = entity + ":" + action;
        return ScopeType.GLOBAL.name().equals(scopeType) ? base : base + "@" + scopeType + ":" + scopeId;
    }
}
