package org.codekraken.doc4ai.audit;

import java.util.List;

import org.codekraken.doc4ai.audit.domain.AuditLog;
import org.springframework.data.repository.Repository;

/** Append-only: deliberately offers no update or delete operation. */
interface AuditLogRepository extends Repository<AuditLog, Long> {

    AuditLog save(AuditLog log);

    List<AuditLog> findAllByOrderByIdAsc();
}
