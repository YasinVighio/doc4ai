package org.codekraken.doc4ai.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.codekraken.doc4ai.FoundationTestSupport;
import org.codekraken.doc4ai.audit.dto.AuditRecord;
import org.codekraken.doc4ai.user.dto.UserSummary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

class AuditServiceTests extends FoundationTestSupport {

    @Test
    @DisplayName("OUT-28: audit record holds actor, action, target and time")
    void shouldRecordActorActionTargetAndTime_whenGroupCreated() {
        var group = groupService.createGroup(SU, "Editors");

        assertThat(auditService.findAll(SU)).anySatisfy(r -> {
            assertThat(r.actor()).isEqualTo(SU);
            assertThat(r.action()).isEqualTo("GROUP_CREATED");
            assertThat(r.targetType()).isNotBlank();
            assertThat(r.targetId()).isEqualTo(String.valueOf(group.id()));
            assertThat(r.createdAt()).isNotNull();
        });
    }

    @Test
    @DisplayName("OUT-28: audit records never contain passwords")
    void shouldNotContainSecrets_whenUsersCreatedAndPasswordsChanged() {
        UserSummary user = createUser("Jane Roe", "jane");
        userService.updatePassword(SU, user.id(), "BrandNewPassw0rd!");

        String dump = auditService.findAll(SU).toString();

        assertThat(dump).doesNotContain(USER_PASSWORD).doesNotContain("BrandNewPassw0rd!").doesNotContain(SU_PASSWORD);
    }

    @Test
    @DisplayName("OUT-29: user without audit-view permission is denied")
    void shouldDenyReading_whenUserLacksAuditViewPermission() {
        createUser("Plain User", "plain");

        assertThatThrownBy(() -> auditService.findAll("plain")).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("OUT-29: user with AUDIT_LOG:VIEW sees the records")
    void shouldReturnRecords_whenUserHasAuditViewPermission() {
        createUserWithPermission("auditor", "AUDIT_LOG", "VIEW");

        assertThat(auditService.findAll("auditor")).extracting(AuditRecord::action).contains("USER_CREATED");
    }

    @Test
    @DisplayName("OUT-29: super user sees the records")
    void shouldReturnRecords_whenUserIsSuperUser() {
        createUser("Jane Roe", "jane");

        assertThat(auditService.findAll(SU)).extracting(AuditRecord::action).contains("USER_CREATED");
    }
}
