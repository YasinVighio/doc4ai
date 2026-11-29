package org.codekraken.doc4ai.bootstrap;

import java.util.Arrays;

import org.codekraken.doc4ai.user.UserService;

/** Prompts for the Super User and creates it, or replaces its password if it already exists. */
class SuperUserPrompt {

    private final ConsoleInput in;
    private final UserService users;

    SuperUserPrompt(ConsoleInput in, UserService users) {
        this.in = in;
        this.users = users;
    }

    void run() {
        String username = in.readLine("Super User username: ").strip();
        while (username.isEmpty()) {
            username = in.readLine("Super User username (required): ").strip();
        }
        char[] password = in.readSecret("Super User password: ");
        while (password.length == 0) {
            password = in.readSecret("Super User password (required): ");
        }
        try {
            users.ensureSuperUser(username, new String(password));
        } finally {
            Arrays.fill(password, '\0');
        }
    }
}
