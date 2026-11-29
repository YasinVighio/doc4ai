package org.codekraken.doc4ai.bootstrap;

import org.codekraken.doc4ai.bootstrap.dto.DatabaseSettings;
import org.codekraken.doc4ai.bootstrap.exception.BootstrapException;

@FunctionalInterface
public interface DatabaseConnectionValidator {

    /** Throws {@link BootstrapException} (without secrets in the message) when the database is unreachable. */
    void validate(DatabaseSettings settings);
}
