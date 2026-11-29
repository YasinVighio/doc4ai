# Outcomes - Phase 3 (MCP tokens, tag search, export, settings, cleanup) - backend only
Sources: docs/fsd.md#17.2, #15, #16, #18.1, #18.3, #23, #24.6-24.7
Context: Boot 4.2, Java 25, Lombok, Liquibase (changes/001, 002), H2 tests. Services take actor username, return DTOs. Existing: UserService (deactivate/delete), DocumentService.listAccessibleDocuments, DocumentCleanupService, PermissionService, AuditService, Document.rejectedAt/rejectionDisposition.
Developer decisions: MCP tools + pgvector deferred; token expiry = optional duration in days (blank = never); retention and cleanup-enabled are Super User settings; cleanup disabled => nothing deleted.

| ID | Outcome | Kind |
|----|---------|------|
| P3-1 | User generates a named MCP token; raw secret returned once, only a hash stored | happy |
| P3-2 | Token without expiry days is valid indefinitely; with N days it is valid before and invalid at/after now+N days | boundary |
| P3-3 | Validating a token returns owning username; unknown, expired or revoked token is rejected | happy/neg |
| P3-4 | User lists own tokens (name, expiry, no secret); cannot see or revoke another user's tokens | perm |
| P3-5 | Revoke deletes the token; it no longer validates | happy |
| P3-6 | Deactivating or deleting a user deletes all their tokens | happy |
| P3-7 | Token secret never appears in audit details; create/revoke audited | happy |
| P3-8 | Tag search returns only documents the user can view, matching all given tags (normalised) | happy/perm |
| P3-9 | Tag search never reveals inaccessible documents | perm |
| P3-10 | Content-only export returns original Markdown (incl. Mermaid) as .md bytes + filename; needs VIEW else not-found | happy/perm |
| P3-11 | Complete export ZIP has `metadata.json` (current version, creator, approver, reviewers, title, type, tags, status) and `content.md` | happy |
| P3-12 | Super User sets date format (valid pattern), retention days (>=0) and cleanup enabled flag; others refused; invalid refused; audited | happy/neg/perm |
| P3-13 | Cleanup (when enabled) deletes REJECTED docs flagged DELETE_AFTER_RETENTION whose rejectedAt + retention days has elapsed, incl. versions | happy |
| P3-14 | Cleanup keeps docs within retention, KEEP_PRIVATE, published, pending and everything else | boundary/regression |
| P3-15 | Cleanup uses the currently configured retention value | happy |
| P3-16 | Cleanup disabled (default) deletes nothing | neg |
| P3-17 | Cleanup is scheduled (cron configurable, default daily) and audits the count removed | happy |

Defaults: retention 30 days, date format `yyyy-MM-dd HH:mm`, cleanup disabled.
