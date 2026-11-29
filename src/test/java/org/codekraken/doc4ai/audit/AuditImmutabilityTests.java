package org.codekraken.doc4ai.audit;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;

import org.codekraken.doc4ai.FoundationTestSupport;
import org.codekraken.doc4ai.audit.domain.AuditLog;
import org.codekraken.doc4ai.audit.dto.AuditRecord;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AuditImmutabilityTests extends FoundationTestSupport {

    private static final List<String> MUTATING_PREFIXES = List.of("delete", "remove", "update", "set", "purge",
            "clear", "truncate");

    private static List<String> mutatingMethodNames(Class<?> type) {
        return Arrays.stream(type.getMethods()).map(Method::getName)
                .filter(name -> MUTATING_PREFIXES.stream().anyMatch(name::startsWith)).sorted().toList();
    }

    @Test
    @DisplayName("P4-11: the audit service exposes no update or delete operation")
    void shouldExposeNoMutation_onAuditService() {
        assertThat(mutatingMethodNames(AuditService.class)).isEmpty();
    }

    @Test
    @DisplayName("P4-11: the audit repository exposes no update or delete operation")
    void shouldExposeNoMutation_onAuditRepository() {
        assertThat(mutatingMethodNames(AuditLogRepository.class)).isEmpty();
    }

    @Test
    @DisplayName("P4-11: audit entries have no setters")
    void shouldHaveNoSetters_onAuditEntity() {
        assertThat(mutatingMethodNames(AuditLog.class)).isEmpty();
    }

    @Test
    @DisplayName("P4-11: recorded entries are returned unchanged and in order, nothing is purged")
    void shouldKeepRecordsUnchanged_whenMoreRecordsAreAdded() {
        auditService.record(SU, "FIRST_ACTION", "THING", "1", "first details");
        List<AuditRecord> before = auditService.findAll(SU);

        auditService.record(SU, "SECOND_ACTION", "THING", "2", "second details");
        List<AuditRecord> after = auditService.findAll(SU);

        assertThat(after).startsWith(before.toArray(new AuditRecord[0]));
        assertThat(after).hasSize(before.size() + 1);
        assertThat(after.getLast().action()).isEqualTo("SECOND_ACTION");
    }
}
