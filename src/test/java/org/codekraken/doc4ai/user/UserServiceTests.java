package org.codekraken.doc4ai.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.stream.IntStream;

import org.codekraken.doc4ai.FoundationTestSupport;
import org.codekraken.doc4ai.audit.dto.AuditRecord;
import org.codekraken.doc4ai.user.dto.UserSummary;
import org.codekraken.doc4ai.user.exception.DuplicateUsernameException;
import org.codekraken.doc4ai.user.exception.SuperUserProtectedException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.authentication.BadCredentialsException;

class UserServiceTests extends FoundationTestSupport {

    @Test
    @DisplayName("OUT-11: super user creates an active user who can authenticate")
    void shouldCreateActiveUser_whenSuperUserCreatesUser() {
        UserSummary created = userService.createUser(SU, "Jane Roe", "jane", USER_PASSWORD);

        assertThat(created.name()).isEqualTo("Jane Roe");
        assertThat(created.username()).isEqualTo("jane");
        assertThat(created.active()).isTrue();
        assertThat(created.superUser()).isFalse();
        assertThat(authenticate("jane", USER_PASSWORD).isAuthenticated()).isTrue();
        assertThat(userService.searchUsers("jane")).extracting(UserSummary::id).containsExactly(created.id());
    }

    @Test
    @DisplayName("OUT-11: user creation is audited with actor and target")
    void shouldAuditUserCreation_whenUserCreated() {
        UserSummary created = createUser("Jane Roe", "jane");

        List<AuditRecord> records = auditService.findAll(SU);

        assertThat(records).anySatisfy(r -> {
            assertThat(r.actor()).isEqualTo(SU);
            assertThat(r.action()).isEqualTo("USER_CREATED");
            assertThat(r.targetId()).isEqualTo(String.valueOf(created.id()));
            assertThat(r.createdAt()).isNotNull();
        });
    }

    @Test
    @DisplayName("OUT-12: duplicate username is rejected regardless of case and creates no user")
    void shouldRejectDuplicate_whenUsernameExistsWithDifferentCase() {
        createUser("John Doe", "john");

        assertThatThrownBy(() -> userService.createUser(SU, "Other John", "JOHN", USER_PASSWORD))
                .isInstanceOf(DuplicateUsernameException.class);

        assertThat(userService.searchUsers("john")).hasSize(1);
    }

    @Test
    @DisplayName("OUT-12: exact duplicate username is rejected")
    void shouldRejectDuplicate_whenUsernameExistsExactly() {
        createUser("John Doe", "john");

        assertThatThrownBy(() -> userService.createUser(SU, "Another", "john", USER_PASSWORD))
                .isInstanceOf(DuplicateUsernameException.class);
    }

    @Test
    @DisplayName("OUT-10: stored password is not plain text after creation")
    void shouldStoreHashedPassword_whenUserCreated() {
        createUser("Jane Roe", "jane");

        String stored = jdbc.queryForObject(
                "select password_hash from app_user where lower(username) = 'jane'", String.class);

        assertThat(stored).isNotBlank().isNotEqualTo(USER_PASSWORD).doesNotContain(USER_PASSWORD);
    }

    @Test
    @DisplayName("OUT-10: stored password is not plain text after password change")
    void shouldStoreHashedPassword_whenPasswordChanged() {
        UserSummary user = createUser("Jane Roe", "jane");

        userService.updatePassword(SU, user.id(), "NewPassw0rd!!");
        String stored = jdbc.queryForObject(
                "select password_hash from app_user where lower(username) = 'jane'", String.class);

        assertThat(stored).isNotBlank().isNotEqualTo("NewPassw0rd!!").doesNotContain("NewPassw0rd!!");
    }

    @Test
    @DisplayName("OUT-10: stored super user password is not plain text")
    void shouldStoreHashedPassword_whenSuperUserEnsured() {
        String stored = jdbc.queryForObject(
                "select password_hash from app_user where lower(username) = 'root'", String.class);

        assertThat(stored).isNotBlank().isNotEqualTo(SU_PASSWORD);
    }

    @Test
    @DisplayName("OUT-16: user without permission cannot create users")
    void shouldDenyCreateUser_whenActorLacksPermission() {
        createUser("Plain User", "plain");

        assertThatThrownBy(() -> userService.createUser("plain", "New", "newbie", USER_PASSWORD))
                .isInstanceOf(AccessDeniedException.class);

        assertThat(userService.searchUsers("newbie")).isEmpty();
    }

    @Test
    @DisplayName("OUT-16: user with USER:CREATE permission can create users")
    void shouldAllowCreateUser_whenActorHasPermission() {
        createUserWithPermission("hr", "USER", "CREATE");

        UserSummary created = userService.createUser("hr", "New Hire", "newhire", USER_PASSWORD);

        assertThat(created.username()).isEqualTo("newhire");
    }

    @Test
    @DisplayName("OUT-16: user without permission cannot update another password")
    void shouldDenyPasswordUpdate_whenActorLacksPermission() {
        UserSummary victim = createUser("Victim", "victim");
        createUser("Plain User", "plain");

        assertThatThrownBy(() -> userService.updatePassword("plain", victim.id(), "HackedPassw0rd!"))
                .isInstanceOf(AccessDeniedException.class);

        assertThat(authenticate("victim", USER_PASSWORD).isAuthenticated()).isTrue();
    }

    @Test
    @DisplayName("OUT-16: user without permission cannot deactivate or delete users")
    void shouldDenyDeactivateAndDelete_whenActorLacksPermission() {
        UserSummary victim = createUser("Victim", "victim");
        createUser("Plain User", "plain");

        assertThatThrownBy(() -> userService.deactivateUser("plain", victim.id()))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> userService.deleteUser("plain", victim.id()))
                .isInstanceOf(AccessDeniedException.class);

        assertThat(authenticate("victim", USER_PASSWORD).isAuthenticated()).isTrue();
    }

    @Test
    @DisplayName("OUT-21: deactivated user cannot log in with the correct password")
    void shouldRefuseLogin_whenUserDeactivated() {
        UserSummary user = createUser("Jane Roe", "jane");

        userService.deactivateUser(SU, user.id());

        assertThatThrownBy(() -> authenticate("jane", USER_PASSWORD))
                .isInstanceOf(AuthenticationException.class);
    }

    @Test
    @DisplayName("OUT-20: deactivated user keeps data and is marked inactive; action audited")
    void shouldKeepUserDataAndAudit_whenUserDeactivated() {
        UserSummary user = createUser("Jane Roe", "jane");

        userService.deactivateUser(SU, user.id());

        assertThat(userService.searchUsers("jane"))
                .singleElement()
                .satisfies(u -> {
                    assertThat(u.id()).isEqualTo(user.id());
                    assertThat(u.active()).isFalse();
                });
        assertThat(auditService.findAll(SU))
                .anySatisfy(r -> {
                    assertThat(r.action()).isEqualTo("USER_DEACTIVATED");
                    assertThat(r.actor()).isEqualTo(SU);
                    assertThat(r.targetId()).isEqualTo(String.valueOf(user.id()));
                });
    }

    @Test
    @DisplayName("OUT-23: super user cannot be deactivated")
    void shouldRejectDeactivation_whenTargetIsSuperUser() {
        long suId = userService.searchUsers(SU).getFirst().id();

        assertThatThrownBy(() -> userService.deactivateUser(SU, suId))
                .isInstanceOf(SuperUserProtectedException.class);

        assertThat(authenticate(SU, SU_PASSWORD).isAuthenticated()).isTrue();
    }

    @Test
    @DisplayName("OUT-23: super user cannot be deleted")
    void shouldRejectDeletion_whenTargetIsSuperUser() {
        long suId = userService.searchUsers(SU).getFirst().id();

        assertThatThrownBy(() -> userService.deleteUser(SU, suId))
                .isInstanceOf(SuperUserProtectedException.class);

        assertThat(userService.searchUsers(SU)).hasSize(1);
    }

    @Test
    @DisplayName("OUT-22: deleted user is removed, cannot log in and deletion is audited")
    void shouldRemoveUserAndAudit_whenUserDeleted() {
        UserSummary user = createUser("Jane Roe", "jane");

        userService.deleteUser(SU, user.id());

        assertThat(userService.searchUsers("jane")).isEmpty();
        assertThatThrownBy(() -> authenticate("jane", USER_PASSWORD))
                .isInstanceOf(AuthenticationException.class);
        assertThat(auditService.findAll(SU))
                .anySatisfy(r -> {
                    assertThat(r.action()).isEqualTo("USER_DELETED");
                    assertThat(r.targetId()).isEqualTo(String.valueOf(user.id()));
                });
    }

    @Test
    @DisplayName("OUT-22: username of a deleted user can be reused")
    void shouldAllowReuse_whenUsernameOfDeletedUser() {
        UserSummary user = createUser("Jane Roe", "jane");
        userService.deleteUser(SU, user.id());

        UserSummary again = userService.createUser(SU, "New Jane", "jane", USER_PASSWORD);

        assertThat(again.id()).isNotEqualTo(user.id());
        assertThat(again.active()).isTrue();
    }

    @Test
    @DisplayName("OUT-24: password reset makes new password work and old fail")
    void shouldAuthenticateWithNewPasswordOnly_whenPasswordReset() {
        UserSummary user = createUser("Jane Roe", "jane");

        userService.updatePassword(SU, user.id(), "BrandNewPassw0rd!");

        assertThat(authenticate("jane", "BrandNewPassw0rd!").isAuthenticated()).isTrue();
        assertThatThrownBy(() -> authenticate("jane", USER_PASSWORD)).isInstanceOf(BadCredentialsException.class);
    }

    @Test
    @DisplayName("OUT-24: password reset is audited without the password value")
    void shouldAuditPasswordResetWithoutSecret_whenPasswordReset() {
        UserSummary user = createUser("Jane Roe", "jane");

        userService.updatePassword(SU, user.id(), "BrandNewPassw0rd!");

        List<AuditRecord> records = auditService.findAll(SU);
        assertThat(records).anySatisfy(r -> {
            assertThat(r.action()).isEqualTo("USER_PASSWORD_RESET");
            assertThat(r.actor()).isEqualTo(SU);
            assertThat(r.targetId()).isEqualTo(String.valueOf(user.id()));
        });
        assertThat(records.toString()).doesNotContain("BrandNewPassw0rd!").doesNotContain(USER_PASSWORD);
    }

    @Test
    @DisplayName("OUT-25: correct credentials authenticate an active user")
    void shouldAuthenticate_whenCredentialsCorrect() {
        createUser("Jane Roe", "jane");

        assertThat(authenticate("jane", USER_PASSWORD).isAuthenticated()).isTrue();
    }

    @Test
    @DisplayName("OUT-25: wrong password and unknown user fail with the same generic error")
    void shouldFailWithSameError_whenPasswordWrongOrUserUnknown() {
        createUser("Jane Roe", "jane");

        Throwable wrongPassword = org.assertj.core.api.Assertions.catchThrowable(
                () -> authenticate("jane", "WrongPassw0rd!"));
        Throwable unknownUser = org.assertj.core.api.Assertions.catchThrowable(
                () -> authenticate("ghost", "WrongPassw0rd!"));

        assertThat(wrongPassword).isInstanceOf(BadCredentialsException.class);
        assertThat(unknownUser).isInstanceOf(BadCredentialsException.class);
        assertThat(unknownUser.getMessage()).isEqualTo(wrongPassword.getMessage());
    }

    @Test
    @DisplayName("OUT-26: search matches name or username, partial and case-insensitive")
    void shouldReturnMatches_whenSearchingByNameOrUsername() {
        UserSummary byName = createUser("Johnny Cash", "jcash");
        UserSummary byUsername = createUser("Someone Else", "bigJOHN");
        createUser("Alice Smith", "alice");

        List<UserSummary> found = userService.searchUsers("john");

        assertThat(found).extracting(UserSummary::id).containsExactlyInAnyOrder(byName.id(), byUsername.id());
    }

    @Test
    @DisplayName("OUT-26: search returns empty list when nothing matches")
    void shouldReturnEmpty_whenNothingMatches() {
        createUser("Alice Smith", "alice");

        assertThat(userService.searchUsers("zzzz")).isEmpty();
    }

    @Test
    @DisplayName("OUT-26: search returns at most 10 results")
    void shouldReturnTenAtMost_whenTwelveUsersMatch() {
        IntStream.rangeClosed(1, 12).forEach(i -> createUser("John Number " + i, "john" + i));

        assertThat(userService.searchUsers("John")).hasSize(10);
    }

    @Test
    @DisplayName("OUT-26: search returns all when exactly 10 match")
    void shouldReturnAllTen_whenExactlyTenMatch() {
        IntStream.rangeClosed(1, 10).forEach(i -> createUser("John Number " + i, "john" + i));

        assertThat(userService.searchUsers("John")).hasSize(10);
    }
}
