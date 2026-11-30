package org.codekraken.doc4ai.bootstrap;

import org.codekraken.doc4ai.bootstrap.dto.DatabaseSettings;
import org.codekraken.doc4ai.bootstrap.exception.BootstrapException;

@FunctionalInterface
public interface DatabaseProvisioner {

    /**
     * Creates the target database when it does not exist yet; never recreates or alters an existing one.
     * Throws {@link BootstrapException} (without secrets in the message) when it cannot be ensured.
     */
    void ensureDatabaseExists(DatabaseSettings settings);
}
