package org.codekraken.doc4ai.web.api;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.codekraken.doc4ai.monitor.MonitorService;
import org.codekraken.doc4ai.monitor.dto.DatabaseStatus;
import org.codekraken.doc4ai.monitor.dto.MemoryReport;
import org.codekraken.doc4ai.monitor.dto.ScheduledJob;
import org.codekraken.doc4ai.monitor.dto.ThreadsReport;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import lombok.RequiredArgsConstructor;

/** Runtime diagnostics; Super User only (security chain for /api/admin plus the service check). */
@RestController
@RequestMapping("/api/admin/monitor")
@RequiredArgsConstructor
class MonitorApiController {

    private final MonitorService monitorService;

    @GetMapping("/threads")
    ThreadsReport threads(Authentication user) {
        return monitorService.threads(user.getName());
    }

    @GetMapping("/jobs")
    List<ScheduledJob> jobs(Authentication user) {
        return monitorService.scheduledJobs(user.getName());
    }

    @GetMapping("/memory")
    MemoryReport memory(Authentication user) {
        return monitorService.memory(user.getName());
    }

    @GetMapping("/database")
    DatabaseStatus database(Authentication user) {
        return monitorService.database(user.getName());
    }

    /** POST because it is expensive and pauses the JVM; the temporary file is removed after streaming. */
    @PostMapping("/heap-dump")
    ResponseEntity<StreamingResponseBody> heapDump(Authentication user) {
        Path file = monitorService.createHeapDump(user.getName());
        StreamingResponseBody body = (OutputStream out) -> {
            try {
                Files.copy(file, out);
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            } finally {
                monitorService.deleteQuietly(file);
            }
        };
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.getFileName().toString()).build().toString())
                .body(body);
    }
}
