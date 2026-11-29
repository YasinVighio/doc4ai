package org.codekraken.doc4ai.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.codekraken.doc4ai.Phase2TestSupport;
import org.codekraken.doc4ai.audit.dto.AuditRecord;
import org.codekraken.doc4ai.document.dto.DocumentDto;
import org.codekraken.doc4ai.document.exception.DocumentNotFoundException;
import org.codekraken.doc4ai.doctype.dto.DocumentTypeDto;
import org.codekraken.doc4ai.privategroup.dto.PrivateGroupDto;
import org.codekraken.doc4ai.privategroup.exception.PrivateGroupNotFoundException;
import org.codekraken.doc4ai.token.McpTokenService;
import org.codekraken.doc4ai.token.dto.CreatedToken;
import org.codekraken.doc4ai.user.dto.UserSummary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;

@ExtendWith(OutputCaptureExtension.class)
class UserLifecycleTests extends Phase2TestSupport {

    private static final String NEW_PASSWORD = "BrandNewPassw0rd!";

    @Autowired
    private McpTokenService tokenService;

    // ---- P4-9 reactivation

    @Test
    @DisplayName("P4-9: Super User reactivates a deactivated user and login works again")
    void shouldAllowLogin_whenSuperUserReactivatesUser() {
        UserSummary jane = createUser("Jane Roe", "jane");
        userService.deactivateUser(SU, jane.id());
        assertThatThrownBy(() -> authenticate("jane", USER_PASSWORD)).isInstanceOf(AuthenticationException.class);

        userService.reactivateUser(SU, jane.id());

        assertThat(authenticate("jane", USER_PASSWORD).isAuthenticated()).isTrue();
        assertThat(userService.searchUsers(SU, "jane")).singleElement()
                .satisfies(u -> assertThat(u.active()).isTrue());
    }

    @Test
    @DisplayName("P4-9: reactivation is audited")
    void shouldAuditReactivation_whenUserReactivated() {
        UserSummary jane = createUser("Jane Roe", "jane");
        userService.deactivateUser(SU, jane.id());

        userService.reactivateUser(SU, jane.id());

        assertThat(auditService.findAll(SU)).anySatisfy(r -> {
            assertThat(r.action()).isEqualTo("USER_REACTIVATED");
            assertThat(r.actor()).isEqualTo(SU);
            assertThat(r.targetId()).isEqualTo(String.valueOf(jane.id()));
        });
    }

    @Test
    @DisplayName("P4-9: tokens deleted on deactivation stay deleted after reactivation")
    void shouldKeepTokensDeleted_whenUserReactivated() {
        UserSummary jane = createUser("Jane Roe", "jane");
        CreatedToken token = tokenService.createToken("jane", "agent", null);
        userService.deactivateUser(SU, jane.id());

        userService.reactivateUser(SU, jane.id());

        assertThat(tokenService.validate(token.secret())).isEmpty();
        assertThat(tokenService.listTokens("jane")).isEmpty();
    }

    @Test
    @DisplayName("P4-9: only the Super User may reactivate a user")
    void shouldDenyReactivation_whenActorIsNotSuperUser() {
        UserSummary jane = createUser("Jane Roe", "jane");
        createUser("Plain User", "plain");
        userService.deactivateUser(SU, jane.id());

        assertThatThrownBy(() -> userService.reactivateUser("plain", jane.id()))
                .isInstanceOf(AccessDeniedException.class);

        assertThatThrownBy(() -> authenticate("jane", USER_PASSWORD)).isInstanceOf(AuthenticationException.class);
    }

    // ---- P4-10 deactivated user's private content

    @Test
    @DisplayName("P4-10: a deactivated user's private documents stay stored and hidden from everyone else")
    void shouldKeepAndHidePrivateDocuments_whenOwnerDeactivated() {
        UserSummary owner = createUser("Owner", "owner");
        createUser("Other", "other");
        DocumentTypeDto type = docType();
        DocumentDto doc = createDoc("owner", type.id(), privateRoot(), "My notes");

        userService.deactivateUser(SU, owner.id());

        Integer stored = jdbc.queryForObject("select count(*) from document where id = ?", Integer.class, doc.id());
        assertThat(stored).isEqualTo(1);
        assertThatThrownBy(() -> documentService.getDocument("other", doc.id()))
                .isInstanceOf(DocumentNotFoundException.class);
        assertThatThrownBy(() -> documentService.getDocument(SU, doc.id()))
                .isInstanceOf(DocumentNotFoundException.class);
        assertThat(documentService.listAccessibleDocuments("other")).isEmpty();
    }

    @Test
    @DisplayName("P4-10: a deactivated user's private groups stay stored and hidden from everyone else")
    void shouldKeepAndHidePrivateGroups_whenOwnerDeactivated() {
        UserSummary owner = createUser("Owner", "owner");
        createUser("Other", "other");
        PrivateGroupDto group = privateGroupService.createPrivateGroup("owner", "Drafts");

        userService.deactivateUser(SU, owner.id());

        Integer stored = jdbc.queryForObject("select count(*) from private_group where id = ?", Integer.class,
                group.id());
        assertThat(stored).isEqualTo(1);
        assertThat(privateGroupService.listPrivateGroups("other")).isEmpty();
        assertThatThrownBy(() -> privateGroupService.getPrivateGroup("other", group.id()))
                .isInstanceOf(PrivateGroupNotFoundException.class);
    }

    @Test
    @DisplayName("P4-10: private documents become visible to the owner again after reactivation")
    void shouldShowPrivateDocumentToOwner_whenOwnerReactivated() {
        UserSummary owner = createUser("Owner", "owner");
        DocumentDto doc = createDoc("owner", docType().id(), privateRoot(), "My notes");
        userService.deactivateUser(SU, owner.id());

        userService.reactivateUser(SU, owner.id());

        assertThat(documentService.getDocument("owner", doc.id()).title()).isEqualTo("My notes");
    }

    // ---- P4-13 autocomplete

    @Test
    @DisplayName("P4-13: autocomplete matches on username and on name, case-insensitively, and only matches")
    void shouldReturnOnlyMatches_whenSearchingByNameOrUsername() {
        createUser("Zed Quillman", "zq");
        createUser("Someone Else", "quill_fan");
        createUser("Unrelated Person", "unrelated");
        UserSummary actor = userWithoutGrants("searcher");

        List<UserSummary> found = userService.searchUsers(actor.username(), "QUILL");

        assertThat(found).extracting(UserSummary::username).containsExactlyInAnyOrder("zq", "quill_fan");
    }

    @Test
    @DisplayName("P4-13: autocomplete returns at most 10 users when more match")
    void shouldCapAtTen_whenMoreThanTenMatch() {
        for (int i = 1; i <= 11; i++) {
            createUser("Dev " + i, "dev" + i);
        }
        userWithoutGrants("searcher");

        assertThat(userService.searchUsers("searcher", "dev")).hasSize(10);
    }

    @Test
    @DisplayName("P4-13: autocomplete returns all 10 when exactly 10 match")
    void shouldReturnAllTen_whenExactlyTenMatch() {
        for (int i = 1; i <= 10; i++) {
            createUser("Dev " + i, "dev" + i);
        }
        userWithoutGrants("searcher");

        assertThat(userService.searchUsers("searcher", "dev")).hasSize(10);
    }

    @Test
    @DisplayName("P4-13: autocomplete returns nothing when nobody matches")
    void shouldReturnNothing_whenNoUserMatches() {
        userWithoutGrants("searcher");

        assertThat(userService.searchUsers("searcher", "nobody-has-this")).isEmpty();
    }

    // ---- P4-14 password reset

    @Test
    @DisplayName("P4-14: Super User resets a password; the new one works and the old one stops working")
    void shouldReplacePassword_whenSuperUserResets() {
        UserSummary jane = createUser("Jane Roe", "jane");

        userService.resetPassword(SU, jane.id(), NEW_PASSWORD);

        assertThat(authenticate("jane", NEW_PASSWORD).isAuthenticated()).isTrue();
        assertThatThrownBy(() -> authenticate("jane", USER_PASSWORD)).isInstanceOf(AuthenticationException.class);
    }

    @Test
    @DisplayName("P4-14: the new password is stored hashed")
    void shouldStoreHash_whenPasswordReset() {
        UserSummary jane = createUser("Jane Roe", "jane");

        userService.resetPassword(SU, jane.id(), NEW_PASSWORD);

        String stored = jdbc.queryForObject("select password_hash from app_user where id = ?", String.class,
                jane.id());
        assertThat(stored).isNotEqualTo(NEW_PASSWORD).doesNotContain(NEW_PASSWORD);
    }

    @Test
    @DisplayName("P4-14: reset is audited without the password value and the password is not logged")
    void shouldAuditWithoutValueAndNotLog_whenPasswordReset(CapturedOutput output) {
        UserSummary jane = createUser("Jane Roe", "jane");

        userService.resetPassword(SU, jane.id(), NEW_PASSWORD);

        List<AuditRecord> records = auditService.findAll(SU);
        assertThat(records).anySatisfy(r -> {
            assertThat(r.action()).isEqualTo("USER_PASSWORD_RESET");
            assertThat(r.targetId()).isEqualTo(String.valueOf(jane.id()));
        });
        assertThat(records).extracting(r -> String.valueOf(r.details())).noneMatch(d -> d.contains(NEW_PASSWORD));
        assertThat(output.getAll()).doesNotContain(NEW_PASSWORD);
    }

    @Test
    @DisplayName("P4-14: users other than the Super User cannot reset passwords and nothing changes")
    void shouldRefuseReset_whenActorIsNotSuperUser() {
        UserSummary jane = createUser("Jane Roe", "jane");
        createUser("Plain User", "plain");

        assertThatThrownBy(() -> userService.resetPassword("plain", jane.id(), NEW_PASSWORD))
                .isInstanceOf(AccessDeniedException.class);

        assertThat(authenticate("jane", USER_PASSWORD).isAuthenticated()).isTrue();
    }
}
