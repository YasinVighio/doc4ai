package org.codekraken.doc4ai.bootstrap;

import org.codekraken.doc4ai.bootstrap.dto.DatabaseSettings;
import org.codekraken.doc4ai.bootstrap.exception.BootstrapException;

import java.util.Map;

import org.codekraken.doc4ai.user.UserService;

/** Production bootstrap: database settings first, then the Super User. */
public class ProdBootstrap {

    private final ConsoleInput in;
    private final DatabaseConnectionValidator validator;
    private final DatabaseProvisioner provisioner;
    private final UserService users;

    public ProdBootstrap(ConsoleInput in, DatabaseConnectionValidator validator, DatabaseProvisioner provisioner,
            UserService users) {
        this.in = in;
        this.validator = validator;
        this.provisioner = provisioner;
        this.users = users;
    }

    /** Resolves and validates the database settings and ensures the database exists; only then prompts for and stores the Super User. */
    public DatabaseSettings run(Map<String, String> env) {
        DatabaseSettings settings = new ProdDatabaseSettingsResolver().resolve(env, in);
        validator.validate(settings);
        provisioner.ensureDatabaseExists(settings);
        try {
            new SuperUserPrompt(in, users).run();
        } catch (BootstrapException e) {
            throw new BootstrapException("Super User username and password are required but no console is "
                    + "available to ask for them; run the application from an interactive terminal");
        }
        return settings;
    }
}
