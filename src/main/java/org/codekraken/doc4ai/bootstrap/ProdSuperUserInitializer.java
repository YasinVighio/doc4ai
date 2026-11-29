package org.codekraken.doc4ai.bootstrap;

import org.codekraken.doc4ai.user.UserService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Under the {@code prod} profile the Super User is prompted for on every start. */
@Component
@Profile("prod")
class ProdSuperUserInitializer implements ApplicationRunner {

    private final UserService users;

    ProdSuperUserInitializer(UserService users) {
        this.users = users;
    }

    @Override
    public void run(ApplicationArguments args) {
        new SuperUserPrompt(new StdConsoleInput(), users).run();
    }
}
