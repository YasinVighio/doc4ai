package org.codekraken.doc4ai.bootstrap;

import java.util.Arrays;
import java.util.Locale;

import org.codekraken.doc4ai.user.UserService;

/** Prompts for the Super User: creates it when absent, otherwise offers to reset its username and password. */
class SuperUserPrompt {

    private final ConsoleInput in;
    private final UserService users;

    SuperUserPrompt(ConsoleInput in, UserService users) {
        this.in = in;
        this.users = users;
    }

    void run() {
        if (!users.superUserExists()) {
            promptCredentials(users::ensureSuperUser);
        } else if (confirmReset()) {
            promptCredentials(users::resetSuperUser);
        }
    }

    private boolean confirmReset() {
        while (true) {
            String answer = in.readLine("A Super User already exists. Reset its username and password? (yes/no): ")
                    .strip().toLowerCase(Locale.ROOT);
            if (answer.equals("y") || answer.equals("yes")) {
                return true;
            }
            if (answer.equals("n") || answer.equals("no")) {
                return false;
            }
        }
    }

    private void promptCredentials(CredentialsAction action) {
        String username = in.readLine("Super User username: ").strip();
        while (username.isEmpty()) {
            username = in.readLine("Super User username (required): ").strip();
        }
        char[] password = in.readSecret("Super User password: ");
        while (password.length == 0) {
            password = in.readSecret("Super User password (required): ");
        }
        try {
            action.apply(username, new String(password));
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    @FunctionalInterface
    private interface CredentialsAction {

        void apply(String username, String password);
    }
}
