package org.codekraken.doc4ai.monitor;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryUsage;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import javax.sql.DataSource;

import org.codekraken.doc4ai.audit.AuditService;
import org.codekraken.doc4ai.monitor.dto.DatabaseStatus;
import org.codekraken.doc4ai.monitor.dto.MemoryReport;
import org.codekraken.doc4ai.monitor.dto.ScheduledJob;
import org.codekraken.doc4ai.monitor.dto.ThreadsReport;
import org.codekraken.doc4ai.monitor.exception.HeapDumpFailedException;
import org.codekraken.doc4ai.user.UserAccountService;
import org.codekraken.doc4ai.user.dto.UserAccount;
import org.springframework.aop.support.AopUtils;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.ScheduledAnnotationBeanPostProcessor;
import org.springframework.scheduling.config.CronTask;
import org.springframework.scheduling.config.FixedDelayTask;
import org.springframework.scheduling.config.FixedRateTask;
import org.springframework.scheduling.config.ScheduledTask;
import org.springframework.scheduling.config.Task;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.scheduling.support.ScheduledMethodRunnable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import com.sun.management.HotSpotDiagnosticMXBean;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;

import lombok.RequiredArgsConstructor;

/** Read-only runtime diagnostics for the Admin Panel. Every operation is limited to the Super User. */
@Service
@RequiredArgsConstructor
public class MonitorService {

    private static final String POSTGRES = "PostgreSQL";

    private final UserAccountService userAccounts;
    private final AuditService auditService;
    private final ScheduledAnnotationBeanPostProcessor scheduling;
    private final DataSource dataSource;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public ThreadsReport threads(String actor) {
        requireSuperUser(actor);
        ThreadMXBean bean = ManagementFactory.getThreadMXBean();
        long[] deadlocked = bean.findDeadlockedThreads();
        Map<String, Long> byState = new TreeMap<>();
        List<ThreadsReport.ThreadRow> rows = new ArrayList<>();
        Map<Long, Boolean> daemonById = new java.util.HashMap<>();
        Thread.getAllStackTraces().keySet().forEach(thread -> daemonById.put(thread.getId(), thread.isDaemon()));
        int daemon = 0;
        for (ThreadInfo info : bean.dumpAllThreads(false, false)) {
            boolean isDaemon = daemonById.getOrDefault(info.getThreadId(), false);
            daemon += isDaemon ? 1 : 0;
            byState.merge(info.getThreadState().name(), 1L, Long::sum);
            long cpu = bean.isThreadCpuTimeSupported() ? bean.getThreadCpuTime(info.getThreadId()) : -1;
            rows.add(new ThreadsReport.ThreadRow(info.getThreadId(), info.getThreadName(),
                    info.getThreadState().name(), isDaemon, cpu < 0 ? -1 : cpu / 1_000_000,
                    info.getLockName(), info.getLockOwnerName()));
        }
        rows.sort(Comparator.comparing(ThreadsReport.ThreadRow::name));
        return new ThreadsReport(rows.size(), daemon, bean.getPeakThreadCount(), bean.getTotalStartedThreadCount(),
                byState, deadlocked == null ? List.of() : Arrays.stream(deadlocked).boxed().toList(), rows);
    }

    public List<ScheduledJob> scheduledJobs(String actor) {
        requireSuperUser(actor);
        Map<Thread, StackTraceElement[]> stacks = Thread.getAllStackTraces();
        List<ScheduledJob> jobs = new ArrayList<>();
        for (ScheduledTask scheduled : scheduling.getScheduledTasks()) {
            Task task = scheduled.getTask();
            String name = task.getRunnable() instanceof ScheduledMethodRunnable method
                    ? AopUtils.getTargetClass(method.getTarget()).getSimpleName() + "." + method.getMethod().getName()
                    : task.getRunnable().toString();
            boolean running = task.getRunnable() instanceof ScheduledMethodRunnable method && isOnAStack(stacks, method);
            jobs.add(new ScheduledJob(name, describeTrigger(task), running ? "RUNNING" : "WAITING", nextRun(task)));
        }
        jobs.sort(Comparator.comparing(ScheduledJob::name));
        return jobs;
    }

    public MemoryReport memory(String actor) {
        requireSuperUser(actor);
        List<MemoryReport.Pool> pools = ManagementFactory.getMemoryPoolMXBeans().stream()
                .map(pool -> new MemoryReport.Pool(pool.getName(), pool.getType().name(), area(pool)))
                .toList();
        List<MemoryReport.Collector> collectors = ManagementFactory.getGarbageCollectorMXBeans().stream()
                .map(gc -> new MemoryReport.Collector(gc.getName(), gc.getCollectionCount(),
                        gc.getCollectionTime()))
                .toList();
        var memory = ManagementFactory.getMemoryMXBean();
        return new MemoryReport(area(memory.getHeapMemoryUsage()), area(memory.getNonHeapMemoryUsage()), pools,
                collectors, ManagementFactory.getRuntimeMXBean().getUptime(),
                Runtime.getRuntime().availableProcessors(),
                ManagementFactory.getOperatingSystemMXBean().getSystemLoadAverage());
    }

    public DatabaseStatus database(String actor) {
        requireSuperUser(actor);
        String product;
        String version;
        try (Connection connection = dataSource.getConnection()) {
            product = connection.getMetaData().getDatabaseProductName();
            version = connection.getMetaData().getDatabaseProductVersion();
        } catch (java.sql.SQLException e) {
            return new DatabaseStatus("unavailable", "", -1, pool(), Map.of());
        }
        long started = System.nanoTime();
        jdbc.queryForObject("select 1", Integer.class);
        long pingMillis = (System.nanoTime() - started) / 1_000_000;
        return new DatabaseStatus(product, version, pingMillis, pool(),
                POSTGRES.equals(product) ? postgresStatistics() : Map.of());
    }

    /** Writes a heap dump of live objects to a new temporary file; the caller must delete it. */
    public Path createHeapDump(String actor) {
        requireSuperUser(actor);
        try {
            Path directory = Files.createTempDirectory("doc4ai-heap");
            Path file = directory.resolve("heap-" + clock.millis() + ".hprof");
            try {
                ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class).dumpHeap(file.toString(), true);
            } catch (IOException | RuntimeException e) {
                deleteQuietly(file);
                throw e;
            }
            auditService.record(actor, "HEAP_DUMP_DOWNLOADED", "SYSTEM", null, null);
            return file;
        } catch (IOException | RuntimeException e) {
            throw new HeapDumpFailedException(e);
        }
    }

    /** Removes a file created by {@link #createHeapDump} together with its temporary directory. */
    public void deleteQuietly(Path file) {
        try {
            Files.deleteIfExists(file);
            Files.deleteIfExists(file.getParent());
        } catch (IOException e) {
            file.toFile().deleteOnExit();
        }
    }

    private Map<String, Object> postgresStatistics() {
        try {
            return new LinkedHashMap<>(jdbc.queryForMap("select numbackends, xact_commit, xact_rollback, blks_read, "
                    + "blks_hit, case when blks_read + blks_hit = 0 then null else "
                    + "round(100.0 * blks_hit / (blks_read + blks_hit), 2) end as cache_hit_percent, "
                    + "tup_returned, tup_fetched, tup_inserted, tup_updated, tup_deleted, deadlocks, temp_files, "
                    + "pg_database_size(current_database()) as size_bytes "
                    + "from pg_stat_database where datname = current_database()"));
        } catch (DataAccessException e) {
            return Map.of();
        }
    }

    private DatabaseStatus.Pool pool() {
        if (!(dataSource instanceof HikariDataSource hikari)) {
            return null;
        }
        HikariPoolMXBean bean = hikari.getHikariPoolMXBean();
        if (bean == null) {
            return null;
        }
        return new DatabaseStatus.Pool(hikari.getPoolName(), bean.getActiveConnections(), bean.getIdleConnections(),
                bean.getTotalConnections(), bean.getThreadsAwaitingConnection(), hikari.getMaximumPoolSize());
    }

    private static boolean isOnAStack(Map<Thread, StackTraceElement[]> stacks, ScheduledMethodRunnable runnable) {
        String className = AopUtils.getTargetClass(runnable.getTarget()).getName();
        String methodName = runnable.getMethod().getName();
        return stacks.values().stream().anyMatch(stack -> Arrays.stream(stack)
                .anyMatch(frame -> frame.getClassName().equals(className) && frame.getMethodName().equals(methodName)));
    }

    private String describeTrigger(Task task) {
        return switch (task) {
            case CronTask cron -> "cron " + cron.getExpression();
            case FixedDelayTask delay -> "fixed delay " + delay.getIntervalDuration();
            case FixedRateTask rate -> "fixed rate " + rate.getIntervalDuration();
            default -> "custom";
        };
    }

    private Instant nextRun(Task task) {
        if (task instanceof CronTask cron && !"-".equals(cron.getExpression())) {
            ZoneId zone = clock.getZone();
            LocalDateTime next = CronExpression.parse(cron.getExpression()).next(LocalDateTime.now(clock));
            return next == null ? null : next.atZone(zone).toInstant();
        }
        return null;
    }

    private static MemoryReport.Area area(MemoryUsage usage) {
        return new MemoryReport.Area(usage.getUsed(), usage.getCommitted(), usage.getMax());
    }

    private static MemoryReport.Area area(MemoryPoolMXBean pool) {
        MemoryUsage usage = pool.getUsage();
        return usage == null ? new MemoryReport.Area(0, 0, -1) : area(usage);
    }

    private void requireSuperUser(String actor) {
        boolean superUser = userAccounts.findByUsername(actor).filter(UserAccount::active)
                .map(UserAccount::superUser).orElse(false);
        if (!superUser) {
            throw new AccessDeniedException("Only the Super User may view diagnostics");
        }
    }
}
