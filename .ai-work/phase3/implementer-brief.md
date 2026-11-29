# Implementer brief - Phase 3
Outcomes: `.ai-work/phase3/outcomes.md` (P3-1..P3-17). Contracts: `.ai-work/phase3/junit-brief.md` "Contracts" - match exactly. Tests: `src/test/java/org/codekraken/doc4ai/{token,settings,document}/` (written by junit-writer). Do not edit tests. Make all new and existing tests pass; return standard report.

## Then-statements
P3-1 secret returned once, SHA-256 hash stored (secret high-entropy random). P3-2/3 expiry = now+days via injected Clock bean (add Clock bean if absent); validate returns username. P3-4/5 list/revoke own only, revoke deletes row. P3-6 call `deleteAllTokensOf` in `UserService.deactivateUser` (UserService.java:49) and `deleteUser` (:59). P3-7 audit via `AuditService.record` (AuditService.java:25) with no secret. P3-8/9 tag search built on viewable docs (reuse `DocumentService.listAccessibleDocuments`, DocumentService.java:114; prefer query-level if easy). P3-10/11 exports; view check reuses DocumentService.getDocument (not-found otherwise); approver/reviewers from DocumentReview (`document/DocumentReviewRepository`). P3-12 settings table + `SettingsService`, Super User only. P3-13..17 cleanup job: `@Scheduled(cron="${doc4ai.cleanup.cron:0 0 3 * * *}")`, `@EnableScheduling`; deletes via existing document delete incl. versions/reviews (see DocumentCleanupService); rejectedAt must come from Clock (check where set in DocumentService.rejectDocument :171).

## Constraints
- New feature packages with `domain|dto|exception|util` sub-packages, Lombok, entities never leave services (follow existing code, e.g. `document/`).
- New Liquibase changelog `changes/003-mcp-settings.yaml` registered in `db.changelog-master.yaml`: tables `mcp_token`(id, user_id FK cascade-free, name, token_hash unique, expires_at null, created_at), `app_setting`(key, value). Must work on PostgreSQL and H2.
- Never log secrets. Super User cannot be bypassed for settings. No REST/UI/MCP-server/pgvector this phase (out of scope).
- Skills: java, spring-boot, spring-data-jpa, hibernate, web-security. JAVA_HOME=~/.jdks/openjdk-25.0.2, `./mvnw -q test`.
- Update `docs/implementation-status.md` rows (tokens, tag search, export, settings, cleanup) accordingly.
