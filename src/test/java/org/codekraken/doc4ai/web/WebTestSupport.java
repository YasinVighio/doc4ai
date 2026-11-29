package org.codekraken.doc4ai.web;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

import org.codekraken.doc4ai.Phase3TestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** Shared fixture for the web layer: MockMvc with the real security chain and session-style users. */
public abstract class WebTestSupport extends Phase3TestSupport {

    protected static final String JSON = "application/json";

    @Autowired
    private WebApplicationContext webContext;

    protected MockMvc mvc;

    @BeforeEach
    void setUpMvc() {
        mvc = MockMvcBuilders.webAppContextSetup(webContext).apply(springSecurity()).build();
    }

    /** A logged-in regular user (the principal name is the actor handed to the services). */
    protected static RequestPostProcessor asUser(String username) {
        return SecurityMockMvcRequestPostProcessors.user(username);
    }

    protected static RequestPostProcessor asSuperUser() {
        return SecurityMockMvcRequestPostProcessors.user(SU).roles("SUPER_USER");
    }

    protected static RequestPostProcessor csrf() {
        return SecurityMockMvcRequestPostProcessors.csrf();
    }
}
