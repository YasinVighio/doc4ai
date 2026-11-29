package org.codekraken.doc4ai.monitor.dto;

import java.util.List;

/** JVM memory usage in bytes; {@code max} is -1 when undefined. */
public record MemoryReport(Area heap, Area nonHeap, List<Pool> pools, List<Collector> collectors,
        long uptimeMillis, int processors, double systemLoadAverage) {

    public record Area(long used, long committed, long max) { }

    public record Pool(String name, String type, Area usage) { }

    public record Collector(String name, long collections, long totalMillis) { }
}
