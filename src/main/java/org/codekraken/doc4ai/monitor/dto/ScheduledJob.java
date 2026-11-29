package org.codekraken.doc4ai.monitor.dto;

import java.time.Instant;

/** A scheduled task; {@code status} is RUNNING while its method is on a thread's stack, otherwise WAITING. */
public record ScheduledJob(String name, String trigger, String status, Instant nextRun) { }
