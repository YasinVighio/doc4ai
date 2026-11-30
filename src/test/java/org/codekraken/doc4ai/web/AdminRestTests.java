package org.codekraken.doc4ai.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.codekraken.doc4ai.settings.SettingsService;
import org.codekraken.doc4ai.user.dto.UserSummary;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.logging.LogLevel;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.test.web.servlet.MvcResult;

/** P4-23: admin REST under /api/admin is for the Super User only. */
class AdminRestTests extends WebTestSupport {

    @Autowired
    private SettingsService settingsService;

    @Autowired
    private LoggingSystem loggingSystem;

    private LogLevel originalLevel;

    private UserSummary bob;

    @AfterEach
    void restoreLogLevel() {
        loggingSystem.setLogLevel("org.codekraken.doc4ai", originalLevel);
    }

    @BeforeEach
    void setUp() {
        originalLevel = loggingSystem.getLoggerConfiguration("org.codekraken.doc4ai").getConfiguredLevel();
        bob = createUser("Bob Builder", "bob");
        createUser("Plain", "plain");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/admin/users", "/api/admin/groups", "/api/admin/settings", "/api/admin/audit"})
    @DisplayName("P4-23: a regular user is forbidden from admin REST (403)")
    void shouldReturn403_whenRegularUserCallsAdmin(String path) throws Exception {
        mvc.perform(get(path).with(asUser("plain"))).andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/admin/users", "/api/admin/groups", "/api/admin/settings", "/api/admin/audit"})
    @DisplayName("P4-23: an unauthenticated admin REST call is 401")
    void shouldReturn401_whenAnonymousCallsAdmin(String path) throws Exception {
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("P4-23: a regular user cannot reset a password or deactivate a user through admin REST")
    void shouldRefuseRegularUser_onAdminWrites() throws Exception {
        mvc.perform(post("/api/admin/users/" + bob.id() + "/password").with(asUser("plain")).with(csrf())
                .contentType(JSON).content("{\"password\":\"Hijacked-Passw0rd!\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/users/" + bob.id() + "/deactivate").with(asUser("plain")).with(csrf()))
                .andExpect(status().isForbidden());

        assertThat(authenticate("bob", USER_PASSWORD).isAuthenticated()).isTrue();
    }

    @Test
    @DisplayName("P4-23: the Super User lists users")
    void shouldListUsers() throws Exception {
        mvc.perform(get("/api/admin/users").with(asSuperUser()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.username=='bob')].name").value("Bob Builder"))
                .andExpect(jsonPath("$[?(@.username=='bob')].active").value(true));
    }

    @Test
    @DisplayName("P4-23: the Super User creates a user who can then authenticate")
    void shouldCreateUser() throws Exception {
        mvc.perform(post("/api/admin/users").with(asSuperUser()).with(csrf()).contentType(JSON)
                .content("{\"name\":\"Carol\",\"username\":\"carol\",\"password\":\"CarolPassw0rd!\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("carol"));

        assertThat(authenticate("carol", "CarolPassw0rd!").isAuthenticated()).isTrue();
    }

    @Test
    @DisplayName("P4-23 / P4-21: creating a user with an existing username is a 409")
    void shouldReturn409_whenUsernameTaken() throws Exception {
        mvc.perform(post("/api/admin/users").with(asSuperUser()).with(csrf()).contentType(JSON)
                .content("{\"name\":\"Other Bob\",\"username\":\"bob\",\"password\":\"BobbyPassw0rd!\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("P4-23: the Super User resets a password and the new one works, the old one does not")
    void shouldResetPassword() throws Exception {
        mvc.perform(post("/api/admin/users/" + bob.id() + "/password").with(asSuperUser()).with(csrf())
                .contentType(JSON).content("{\"password\":\"BrandNewPassw0rd!\"}"))
                .andExpect(status().isNoContent());

        assertThat(authenticate("bob", "BrandNewPassw0rd!").isAuthenticated()).isTrue();
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> authenticate("bob", USER_PASSWORD))
                .isInstanceOf(org.springframework.security.core.AuthenticationException.class);
    }

    @Test
    @DisplayName("P4-23: deactivate blocks login and reactivate restores it")
    void shouldDeactivateAndReactivateUser() throws Exception {
        mvc.perform(post("/api/admin/users/" + bob.id() + "/deactivate").with(asSuperUser()).with(csrf()))
                .andExpect(status().isNoContent());
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> authenticate("bob", USER_PASSWORD))
                .isInstanceOf(org.springframework.security.core.AuthenticationException.class);

        mvc.perform(post("/api/admin/users/" + bob.id() + "/reactivate").with(asSuperUser()).with(csrf()))
                .andExpect(status().isNoContent());

        assertThat(authenticate("bob", USER_PASSWORD).isAuthenticated()).isTrue();
    }

    @Test
    @DisplayName("P4-23: the Super User creates a group, adds a member and grants a permission")
    void shouldManageGroupsMembersAndPermissions() throws Exception {
        MvcResult created = mvc.perform(post("/api/admin/groups").with(asSuperUser()).with(csrf())
                .contentType(JSON).content("{\"name\":\"Editors\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Editors"))
                .andReturn();
        long groupId = ((Number) com.jayway.jsonpath.JsonPath.read(created.getResponse().getContentAsString(),
                "$.id")).longValue();

        mvc.perform(post("/api/admin/groups/" + groupId + "/members").with(asSuperUser()).with(csrf())
                .contentType(JSON).content("{\"userId\":%d}".formatted(bob.id())))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/admin/groups/" + groupId + "/permissions").with(asSuperUser()).with(csrf())
                .contentType(JSON).content("{\"entity\":\"WORKSPACE\",\"action\":\"CREATE\"}"))
                .andExpect(status().isNoContent());

        assertThat(groupService.memberIds(groupId)).containsExactly(bob.id());
        assertThat(groupService.permissionsOf(groupId)).anyMatch(p -> p.contains("WORKSPACE")
                && p.contains("CREATE"));
        mvc.perform(get("/api/admin/groups").with(asSuperUser()))
                .andExpect(jsonPath("$[?(@.name=='Editors')]").isNotEmpty());
    }

    @Test
    @DisplayName("P4-23: the Super User reads and updates settings (date format, retention, cleanup)")
    void shouldReadAndUpdateSettings() throws Exception {
        mvc.perform(put("/api/admin/settings").with(asSuperUser()).with(csrf()).contentType(JSON)
                .content("{\"dateFormat\":\"yyyy/MM/dd\",\"rejectedRetentionDays\":45,"
                        + "\"rejectedCleanupEnabled\":false,\"logLevel\":\"INFO\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dateFormat").value("yyyy/MM/dd"));

        mvc.perform(get("/api/admin/settings").with(asSuperUser()))
                .andExpect(jsonPath("$.dateFormat").value("yyyy/MM/dd"))
                .andExpect(jsonPath("$.rejectedRetentionDays").value(45))
                .andExpect(jsonPath("$.rejectedCleanupEnabled").value(false));
        assertThat(settingsService.current().rejectedRetentionDays()).isEqualTo(45);
    }

    @Test
    @DisplayName("OUT-L8: GET and PUT /api/admin/settings carry logLevel and apply it")
    void shouldReadAndUpdateLogLevel() throws Exception {
        mvc.perform(get("/api/admin/settings").with(asSuperUser()))
                .andExpect(jsonPath("$.logLevel").value("INFO"));

        mvc.perform(put("/api/admin/settings").with(asSuperUser()).with(csrf()).contentType(JSON)
                .content("{\"dateFormat\":\"yyyy/MM/dd\",\"rejectedRetentionDays\":45,"
                        + "\"rejectedCleanupEnabled\":true,\"logLevel\":\"DEBUG\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.logLevel").value("DEBUG"));

        mvc.perform(get("/api/admin/settings").with(asSuperUser()))
                .andExpect(jsonPath("$.logLevel").value("DEBUG"))
                .andExpect(jsonPath("$.dateFormat").value("yyyy/MM/dd"))
                .andExpect(jsonPath("$.rejectedRetentionDays").value(45))
                .andExpect(jsonPath("$.rejectedCleanupEnabled").value(true));
        assertThat(loggingSystem.getLoggerConfiguration("org.codekraken.doc4ai").getConfiguredLevel())
                .isEqualTo(LogLevel.DEBUG);
    }

    @ParameterizedTest
    @ValueSource(strings = {"VERBOSE", ""})
    @DisplayName("OUT-L4: an invalid log level is a 400 and nothing changes")
    void shouldRejectInvalidLogLevel(String level) throws Exception {
        mvc.perform(put("/api/admin/settings").with(asSuperUser()).with(csrf()).contentType(JSON)
                .content("{\"dateFormat\":\"yyyy/MM/dd\",\"rejectedRetentionDays\":45,"
                        + "\"rejectedCleanupEnabled\":true,\"logLevel\":\"" + level + "\"}"))
                .andExpect(status().isBadRequest());

        assertThat(settingsService.current().logLevel()).isEqualTo("INFO");
        assertThat(settingsService.current().dateFormat()).isNotEqualTo("yyyy/MM/dd");
    }

    @Test
    @DisplayName("OUT-L5: a regular user cannot change the log level through REST")
    void shouldForbidLogLevelChange_forRegularUser() throws Exception {
        mvc.perform(put("/api/admin/settings").with(asUser("plain")).with(csrf()).contentType(JSON)
                .content("{\"dateFormat\":\"yyyy/MM/dd\",\"rejectedRetentionDays\":45,"
                        + "\"rejectedCleanupEnabled\":true,\"logLevel\":\"TRACE\"}"))
                .andExpect(status().isForbidden());

        assertThat(settingsService.current().logLevel()).isEqualTo("INFO");
    }

    @Test
    @DisplayName("P4-23: an invalid retention value is a client error and settings stay unchanged")
    void shouldRejectInvalidSettings() throws Exception {
        int before = settingsService.current().rejectedRetentionDays();

        mvc.perform(put("/api/admin/settings").with(asSuperUser()).with(csrf()).contentType(JSON)
                .content("{\"dateFormat\":\"yyyy-MM-dd\",\"rejectedRetentionDays\":-5,"
                        + "\"rejectedCleanupEnabled\":true,\"logLevel\":\"INFO\"}"))
                .andExpect(status().is4xxClientError());

        assertThat(settingsService.current().rejectedRetentionDays()).isEqualTo(before);
    }

    @Test
    @DisplayName("P4-23: the audit view shows who did what and never the password value")
    void shouldShowAuditWithoutPasswordValue() throws Exception {
        userService.resetPassword(SU, bob.id(), "AuditedPassw0rd!");

        MvcResult result = mvc.perform(get("/api/admin/audit").with(asSuperUser()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.action=='USER_PASSWORD_RESET')].actor").value(SU))
                .andReturn();

        assertThat(result.getResponse().getContentAsString()).doesNotContain("AuditedPassw0rd!");
    }

    @Test
    @DisplayName("P4-23: audit has no write endpoint (immutable): PUT and DELETE are not allowed")
    void shouldNotOfferAuditWrites() throws Exception {
        mvc.perform(put("/api/admin/audit").with(asSuperUser()).with(csrf()).contentType(JSON).content("[]"))
                .andExpect(status().is4xxClientError());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/admin/audit")
                .with(asSuperUser()).with(csrf()))
                .andExpect(status().is4xxClientError());
    }
}
