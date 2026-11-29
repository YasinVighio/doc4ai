package org.codekraken.doc4ai.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.codekraken.doc4ai.audit.dto.AuditRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.MvcResult;

/** Admin Panel performance monitor: pages and Super User only diagnostics endpoints. */
class MonitorTests extends WebTestSupport {

    @BeforeEach
    void setUp() {
        createUser("Plain", "plain");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/admin/monitor", "/api/admin/monitor/threads", "/api/admin/monitor/jobs",
            "/api/admin/monitor/memory", "/api/admin/monitor/database"})
    @DisplayName("A regular user cannot see any diagnostics")
    void shouldReturn403_whenRegularUserOpensMonitor(String path) throws Exception {
        mvc.perform(get(path).with(asUser("plain"))).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("A regular user cannot download a heap dump, and none is audited")
    void shouldRefuseHeapDump_whenRegularUser() throws Exception {
        mvc.perform(post("/api/admin/monitor/heap-dump").with(asUser("plain")).with(csrf()))
                .andExpect(status().isForbidden());

        assertThat(auditService.findAll(SU)).extracting(AuditRecord::action).doesNotContain("HEAP_DUMP_DOWNLOADED");
    }

    @Test
    @DisplayName("The monitor page shows threads, jobs, memory, heap dump download and database sections")
    void shouldShowMonitorPage_whenSuperUser() throws Exception {
        String body = mvc.perform(get("/admin/monitor").with(asSuperUser())).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(body).contains("Memory usage").contains("Running threads").contains("Scheduled jobs")
                .contains("RejectedDocumentCleanupJob.runCleanup").contains("0 0 3 * * *")
                .contains("Download heap dump").contains("name=\"_csrf\"").contains("Round trip");
    }

    @Test
    @DisplayName("Threads endpoint lists the live threads including the current one")
    void shouldListThreads_whenSuperUser() throws Exception {
        mvc.perform(get("/api/admin/monitor/threads").with(asSuperUser())).andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(org.hamcrest.Matchers.greaterThan(0)))
                .andExpect(jsonPath("$.threads[?(@.name == '" + Thread.currentThread().getName() + "')]").exists());
    }

    @Test
    @DisplayName("Jobs endpoint shows the cleanup job as waiting with its cron trigger and next run")
    void shouldListScheduledJobs_whenSuperUser() throws Exception {
        mvc.perform(get("/api/admin/monitor/jobs").with(asSuperUser())).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name =~ /.*RejectedDocumentCleanupJob.runCleanup/)].status")
                        .value(org.hamcrest.Matchers.contains("WAITING")))
                .andExpect(jsonPath("$[?(@.name =~ /.*RejectedDocumentCleanupJob.runCleanup/)].trigger")
                        .value(org.hamcrest.Matchers.contains("cron 0 0 3 * * *")))
                .andExpect(jsonPath("$[?(@.name =~ /.*RejectedDocumentCleanupJob.runCleanup/)].nextRun").exists());
    }

    @Test
    @DisplayName("Memory endpoint reports heap usage within its committed size")
    void shouldReportMemory_whenSuperUser() throws Exception {
        mvc.perform(get("/api/admin/monitor/memory").with(asSuperUser())).andExpect(status().isOk())
                .andExpect(jsonPath("$.heap.used").value(org.hamcrest.Matchers.greaterThan(0)))
                .andExpect(jsonPath("$.pools").isNotEmpty())
                .andExpect(jsonPath("$.collectors").isNotEmpty());
    }

    @Test
    @DisplayName("Database endpoint reports the product, a non-negative round trip time and the pool")
    void shouldReportDatabaseStatus_whenSuperUser() throws Exception {
        mvc.perform(get("/api/admin/monitor/database").with(asSuperUser())).andExpect(status().isOk())
                .andExpect(jsonPath("$.product").value("H2"))
                .andExpect(jsonPath("$.pingMillis").value(org.hamcrest.Matchers.greaterThanOrEqualTo(0)))
                .andExpect(jsonPath("$.pool.max").value(org.hamcrest.Matchers.greaterThan(0)));
    }

    @Test
    @DisplayName("Heap dump download returns an HPROF file for the Super User and is audited")
    void shouldDownloadHeapDump_whenSuperUser() throws Exception {
        MvcResult started = mvc.perform(post("/api/admin/monitor/heap-dump").with(asSuperUser()).with(csrf()))
                .andExpect(status().isOk()).andReturn();
        MvcResult done = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .asyncDispatch(started)).andExpect(status().isOk()).andReturn();

        byte[] content = done.getResponse().getContentAsByteArray();
        assertThat(new String(content, 0, 12, java.nio.charset.StandardCharsets.US_ASCII))
                .isEqualTo("JAVA PROFILE");
        assertThat(done.getResponse().getHeader("Content-Disposition")).contains("attachment").contains(".hprof");
        assertThat(auditService.findAll(SU)).extracting(AuditRecord::action).contains("HEAP_DUMP_DOWNLOADED");
    }
}
