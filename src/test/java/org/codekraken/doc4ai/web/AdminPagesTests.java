package org.codekraken.doc4ai.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.codekraken.doc4ai.settings.SettingsService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.logging.LogLevel;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MvcResult;

/** P4-25 (admin pages) and P4-27 (actuator, login/logout). */
class AdminPagesTests extends WebTestSupport {

    @Autowired
    private SettingsService settingsService;

    @Autowired
    private LoggingSystem loggingSystem;

    private LogLevel originalLevel;

    @AfterEach
    void restoreLogLevel() {
        loggingSystem.setLogLevel("org.codekraken.doc4ai", originalLevel);
    }

    @BeforeEach
    void setUp() {
        originalLevel = loggingSystem.getLoggerConfiguration("org.codekraken.doc4ai").getConfiguredLevel();
        bobbyId = createUser("Bobby Tables", "bobby").id();
        plainId = createUser("Plain", "plain").id();
    }

    private long bobbyId;
    private long plainId;

    @ParameterizedTest
    @ValueSource(strings = {"/admin", "/admin/users", "/admin/groups", "/admin/settings", "/admin/audit"})
    @DisplayName("P4-25: a regular user gets 403 on every admin page")
    void shouldReturn403_whenRegularUserOpensAdminPage(String path) throws Exception {
        mvc.perform(get(path).with(asUser("plain"))).andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/admin/users", "/admin/groups", "/admin/settings", "/admin/audit"})
    @DisplayName("P4-25: an anonymous visitor to an admin page is redirected to login")
    void shouldRedirectToLogin_whenAnonymousOpensAdminPage(String path) throws Exception {
        mvc.perform(get(path)).andExpect(status().is3xxRedirection()).andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    @DisplayName("P4-25: the users page lists users for the Super User")
    void shouldShowUsersPage() throws Exception {
        String body = mvc.perform(get("/admin/users").with(asSuperUser())).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(body).contains("bobby").contains("Bobby Tables").contains("name=\"_csrf\"");
    }

    @Test
    @DisplayName("P4-25: the groups page lists groups for the Super User")
    void shouldShowGroupsPage() throws Exception {
        groupService.createGroup(SU, "Reviewers Guild");

        String body = mvc.perform(get("/admin/groups").with(asSuperUser())).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(body).contains("Reviewers Guild");
    }

    @Test
    @DisplayName("P4-25: the settings page shows the current date format and has a CSRF-protected form")
    void shouldShowSettingsPage() throws Exception {
        String format = settingsService.current().dateFormat();

        String body = mvc.perform(get("/admin/settings").with(asSuperUser())).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(body).contains(format).contains("<form").contains("name=\"_csrf\"");
    }

    @Test
    @DisplayName("OUT-L1: the settings page preselects INFO by default")
    void shouldPreselectInfo_onSettingsPage() throws Exception {
        String body = mvc.perform(get("/admin/settings").with(asSuperUser())).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(body).containsPattern("(?s)<option[^>]*value=\"INFO\"[^>]*selected|<option[^>]*selected[^>]*value=\"INFO\"")
                .contains("name=\"logLevel\"");
    }

    @Test
    @DisplayName("OUT-L2: saving DEBUG on the settings page stores it, shows it on reload and applies it")
    void shouldSaveLogLevel_fromSettingsPage() throws Exception {
        mvc.perform(post("/admin/settings").with(asSuperUser()).with(csrf())
                .param("dateFormat", "dd.MM.yyyy").param("rejectedRetentionDays", "14")
                .param("cleanupEnabled", "true").param("logLevel", "DEBUG"))
                .andExpect(status().is3xxRedirection());

        String body = mvc.perform(get("/admin/settings").with(asSuperUser())).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(body).containsPattern("(?s)<option[^>]*value=\"DEBUG\"[^>]*selected|<option[^>]*selected[^>]*value=\"DEBUG\"");
        assertThat(settingsService.current().logLevel()).isEqualTo("DEBUG");
        assertThat(settingsService.current().dateFormat()).isEqualTo("dd.MM.yyyy");
        assertThat(settingsService.current().rejectedRetentionDays()).isEqualTo(14);
        assertThat(settingsService.current().rejectedCleanupEnabled()).isTrue();
        assertThat(loggingSystem.getLoggerConfiguration("org.codekraken.doc4ai").getConfiguredLevel())
                .isEqualTo(LogLevel.DEBUG);
    }

    @Test
    @DisplayName("OUT-L4: an unknown level on the settings page is rejected and nothing changes")
    void shouldRejectInvalidLogLevel_fromSettingsPage() throws Exception {
        mvc.perform(post("/admin/settings").with(asSuperUser()).with(csrf())
                .param("dateFormat", "dd.MM.yyyy").param("rejectedRetentionDays", "14")
                .param("logLevel", "VERBOSE"))
                .andExpect(status().is4xxClientError());

        assertThat(settingsService.current().logLevel()).isEqualTo("INFO");
        assertThat(settingsService.current().dateFormat()).isNotEqualTo("dd.MM.yyyy");
    }

    @Test
    @DisplayName("OUT-L5: a regular user cannot post a log level change")
    void shouldForbidLogLevelPost_forRegularUser() throws Exception {
        mvc.perform(post("/admin/settings").with(asUser("plain")).with(csrf())
                .param("dateFormat", "dd.MM.yyyy").param("rejectedRetentionDays", "14")
                .param("logLevel", "TRACE"))
                .andExpect(status().isForbidden());

        assertThat(settingsService.current().logLevel()).isEqualTo("INFO");
    }

    @Test
    @DisplayName("P4-25: the audit page shows recorded actions with their actor")
    void shouldShowAuditPage() throws Exception {
        userService.resetPassword(SU, bobbyId, "AnotherPassw0rd!");

        String body = mvc.perform(get("/admin/audit").with(asSuperUser())).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(body).contains("USER_PASSWORD_RESET").contains(SU).doesNotContain("AnotherPassw0rd!");
    }

    @Test
    @DisplayName("P4-27: logging in with valid credentials redirects to the home page and opens a session")
    void shouldLogIn_withValidCredentials() throws Exception {
        MvcResult login = mvc.perform(post("/login").with(csrf()).param("username", "plain")
                .param("password", USER_PASSWORD))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andReturn();

        MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);
        mvc.perform(get("/").session(session)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("P4-27: logging in with a wrong password goes back to the login page with an error")
    void shouldNotLogIn_withWrongPassword() throws Exception {
        mvc.perform(post("/login").with(csrf()).param("username", "plain").param("password", "WrongPassw0rd!"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    @DisplayName("P4-27: a deactivated user cannot log in through the form")
    void shouldNotLogIn_whenDeactivated() throws Exception {
        userService.deactivateUser(SU, plainId);

        mvc.perform(post("/login").with(csrf()).param("username", "plain").param("password", USER_PASSWORD))
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    @DisplayName("P4-27: logout ends the session and returns to the login page")
    void shouldLogOut() throws Exception {
        MvcResult login = mvc.perform(post("/login").with(csrf()).param("username", "plain")
                .param("password", USER_PASSWORD)).andReturn();
        MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);

        mvc.perform(post("/logout").with(csrf()).session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?logout"));

        mvc.perform(get("/").session(session)).andExpect(status().is3xxRedirection());
    }

    @Test
    @DisplayName("P4-27: actuator stays Super User only: anonymous 401, regular user 403, Super User 200")
    void shouldKeepActuatorSuperUserOnly() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/health")
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                        .httpBasic("plain", USER_PASSWORD)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/actuator/health")
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                        .httpBasic(SU, SU_PASSWORD)))
                .andExpect(status().isOk());
    }
}
