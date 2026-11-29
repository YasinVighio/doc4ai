package org.codekraken.doc4ai.common;

import org.hibernate.Hibernate;

/**
 * Equality policy for persistent entities: two entities are equal when they are of the same type and have the
 * same, assigned identifier. An entity without an identifier is equal only to itself. The hash code depends on the
 * type only, so it stays stable when the identifier is assigned on save.
 */
public abstract class IdentifiedEntity {

    /** The primary key; {@code null} until the entity is saved. */
    protected abstract Object identifier();

    @Override
    public final boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof IdentifiedEntity that) || Hibernate.getClass(this) != Hibernate.getClass(that)) {
            return false;
        }
        Object id = identifier();
        return id != null && id.equals(that.identifier());
    }

    @Override
    public final int hashCode() {
        return Hibernate.getClass(this).hashCode();
    }
}
