package org.codekraken.doc4ai.bootstrap;

import org.codekraken.doc4ai.user.UserService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Creates (or updates) the Super User from {@code doc4ai.superuser.*}; configured only for development. */
@Component
@ConditionalOnProperty("doc4ai.superuser.username")
public class DevSuperUserInitializer implements ApplicationRunner {

    private final UserService users;
    private final String username;
    private final String password;

    DevSuperUserInitializer(UserService users, @Value("${doc4ai.superuser.username}") String username,
            @Value("${doc4ai.superuser.password}") String password) {
        this.users = users;
        this.username = username;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        users.ensureSuperUser(username, password);
    }
}
