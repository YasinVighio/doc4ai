package org.codekraken.doc4ai.security;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.codekraken.doc4ai.FoundationTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

class ActuatorSecurityTests extends FoundationTestSupport {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    @BeforeEach
    void setUpMvc() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        createUser("Plain User", "plain");
    }

    @ParameterizedTest
    @ValueSource(strings = {"health", "metrics", "threaddump", "heapdump"})
    @DisplayName("OUT-27: anonymous request to actuator endpoint is unauthorised")
    void shouldReturn401_whenAnonymous(String endpoint) throws Exception {
        mvc.perform(get("/actuator/" + endpoint)).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @ValueSource(strings = {"health", "metrics", "threaddump", "heapdump"})
    @DisplayName("OUT-27: regular user is forbidden from actuator endpoint")
    void shouldReturn403_whenNotSuperUser(String endpoint) throws Exception {
        mvc.perform(get("/actuator/" + endpoint).with(httpBasic("plain", USER_PASSWORD)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("OUT-27: wrong credentials on actuator are unauthorised")
    void shouldReturn401_whenWrongPassword() throws Exception {
        mvc.perform(get("/actuator/health").with(httpBasic(SU, "WrongPassw0rd!")))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @ValueSource(strings = {"health", "metrics", "threaddump"})
    @DisplayName("OUT-27: super user can read actuator endpoint over HTTP Basic")
    void shouldReturn200_whenSuperUser(String endpoint) throws Exception {
        mvc.perform(get("/actuator/" + endpoint).with(httpBasic(SU, SU_PASSWORD)))
                .andExpect(status().isOk());
    }
}
