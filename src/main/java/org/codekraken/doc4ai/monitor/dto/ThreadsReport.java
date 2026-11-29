package org.codekraken.doc4ai.monitor.dto;

import java.util.List;
import java.util.Map;

/** Snapshot of the JVM threads. */
public record ThreadsReport(int total, int daemon, int peak, long startedTotal, Map<String, Long> countByState,
        List<Long> deadlockedThreadIds, List<ThreadRow> threads) {

    public record ThreadRow(long id, String name, String state, boolean daemon, long cpuMillis, String waitingOn,
            String lockOwner) { }
}
