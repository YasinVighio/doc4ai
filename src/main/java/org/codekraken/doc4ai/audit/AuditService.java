package org.codekraken.doc4ai.audit;

import java.time.Clock;
import java.util.List;

import org.codekraken.doc4ai.audit.domain.AuditLog;
import org.codekraken.doc4ai.audit.dto.AuditRecord;
import org.codekraken.doc4ai.security.PermissionService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

/** Writes audit records in the caller's transaction and lets authorised users read them. */
@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogRepository repository;
    private final PermissionService permissionService;

    /** Records an action. Details must never contain secrets. */
    @Transactional
    public void record(String actor, String action, String targetType, String targetId, String details) {
        repository.save(new AuditLog(actor, action, targetType, targetId, details, Clock.systemUTC().instant()));
    }

    @Transactional(readOnly = true)
    public List<AuditRecord> findAll(String actor) {
        if (!permissionService.isAllowed(actor, "AUDIT_LOG", "VIEW")) {
            throw new AccessDeniedException("Missing permission AUDIT_LOG:VIEW");
        }
        return repository.findAllByOrderByIdAsc().stream()
                .map(log -> new AuditRecord(log.getActor(), log.getAction(), log.getTargetType(), log.getTargetId(),
                        log.getCreatedAt(), log.getDetails()))
                .toList();
    }
}
