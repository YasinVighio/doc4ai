package org.codekraken.doc4ai.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.codekraken.doc4ai.FoundationTestSupport;
import org.codekraken.doc4ai.user.dto.UserSummary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;

class SessionRemovalTests extends FoundationTestSupport {

    @Autowired
    private SessionRegistry sessionRegistry;

    @Autowired
    private UserDetailsService userDetailsService;

    @Test
    @DisplayName("OUT-20: deactivating a user removes all of their sessions")
    void shouldRemoveSessions_whenUserDeactivated() {
        UserSummary user = createUser("Jane Roe", "jane");
        UserDetails principal = userDetailsService.loadUserByUsername("jane");
        sessionRegistry.registerNewSession("session-1", principal);
        sessionRegistry.registerNewSession("session-2", principal);

        userService.deactivateUser(SU, user.id());

        assertThat(sessionRegistry.getAllSessions(principal, false)).isEmpty();
    }

    @Test
    @DisplayName("OUT-20: deactivating a user leaves other users' sessions alone")
    void shouldKeepOtherSessions_whenUserDeactivated() {
        UserSummary user = createUser("Jane Roe", "jane");
        createUser("Bob Ray", "bob");
        UserDetails bob = userDetailsService.loadUserByUsername("bob");
        sessionRegistry.registerNewSession("bob-session", bob);

        userService.deactivateUser(SU, user.id());

        assertThat(sessionRegistry.getAllSessions(bob, false)).hasSize(1);
    }

    @Test
    @DisplayName("OUT-22: deleting a user removes all of their sessions")
    void shouldRemoveSessions_whenUserDeleted() {
        UserSummary user = createUser("Jane Roe", "jane");
        UserDetails principal = userDetailsService.loadUserByUsername("jane");
        sessionRegistry.registerNewSession("session-1", principal);

        userService.deleteUser(SU, user.id());

        assertThat(sessionRegistry.getAllSessions(principal, false)).isEmpty();
    }
}
