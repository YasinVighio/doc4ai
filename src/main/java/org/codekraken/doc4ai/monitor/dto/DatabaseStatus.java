package org.codekraken.doc4ai.monitor.dto;

import java.util.Map;

/** Database health: product, round-trip time, connection pool state and (PostgreSQL only) server statistics. */
public record DatabaseStatus(String product, String version, long pingMillis, Pool pool,
        Map<String, Object> statistics) {

    public record Pool(String name, int active, int idle, int total, int waiting, int max) { }
}
