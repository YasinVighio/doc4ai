package org.codekraken.doc4ai.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SuperUserResetTests {

    @Autowired
    private UserService userService;

    @Autowired
    private AuthenticationManager authenticationManager;

    @Test
    @DisplayName("OUT-11: no Super User exists in an empty database")
    void shouldReportNoSuperUser_whenNoneCreated() {
        assertThat(userService.superUserExists()).isFalse();
    }

    @Test
    @DisplayName("OUT-12: a created Super User is reported as existing")
    void shouldReportSuperUser_whenOneCreated() {
        userService.ensureSuperUser("root", "RootPassw0rd!");

        assertThat(userService.superUserExists()).isTrue();
    }

    @Test
    @DisplayName("OUT-13: reset replaces username and password of the existing Super User")
    void shouldReplaceUsernameAndPassword_whenReset() {
        userService.ensureSuperUser("root", "RootPassw0rd!");

        userService.resetSuperUser("boss", "BossPassw0rd!");

        assertThat(authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated("boss", "BossPassw0rd!")).isAuthenticated())
                .isTrue();
        assertThatThrownBy(() -> authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated("root", "RootPassw0rd!")))
                .isInstanceOf(BadCredentialsException.class);
        assertThat(userService.searchUsers("root")).isEmpty();
        assertThat(userService.searchUsers("boss")).singleElement()
                .satisfies(u -> assertThat(u.superUser()).isTrue());
    }
}
