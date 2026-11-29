# JUnit brief - Phase 3
Outcomes: `.ai-work/phase3/outcomes.md` (P3-1..P3-17). Expected values come from outcomes, never from implementation. Copy style/setup from existing tests (`src/test/java/org/codekraken/doc4ai/document/DocumentReviewTests.java`, SpringBootTest, H2) and phase-2 contracts (`.ai-work/phase2/junit-brief.md`). Java: JAVA_HOME=~/.jdks/openjdk-25.0.2, `./mvnw`. Skills: java, spring-boot, spring-data-jpa. Tests go under `src/test/java/org/codekraken/doc4ai/<feature>/`. Tests must compile against the contracts below and fail (red) because they are not implemented.

## Contracts (actor = username; DTOs are records)
`token.McpTokenService`:
- `CreatedToken createToken(String actor, String name, Integer expiresInDays /*null = never*/)`; `CreatedToken(long id, String name, String secret, Instant expiresAt)`
- `List<McpTokenDto> listTokens(String actor)`; `McpTokenDto(long id,String name,Instant expiresAt,Instant createdAt)` (no secret)
- `void revokeToken(String actor, long tokenId)` - other user's/missing -> `token.exception.McpTokenNotFoundException`
- `Optional<String> validate(String secret)` -> owning username; empty if unknown/expired/revoked
- `void deleteAllTokensOf(long userId)`
- Time: service uses an injected `java.time.Clock` bean (tests may override with `@MockitoBean`/test config Clock).
`document.DocumentSearchService`: `List<DocumentDto> searchByTags(String actor, Set<String> tags)` (all tags must match; tags normalised trim+lowercase).
`document.DocumentExportService`: `ExportFile exportContent(String actor,long id)` (filename `<title>.md`, bytes = original content UTF-8); `ExportFile exportComplete(String actor,long id)` (filename `<title>.zip`; entries `metadata.json`, `content.md`); `ExportFile(String filename,String contentType,byte[] bytes)`. Not viewable -> `DocumentNotFoundException`. metadata.json keys: `version`, `creator`, `approver`, `reviewers` (array), `title`, `documentType`, `tags` (array), `status`.
`settings.SettingsService`: `AppSettingsDto getSettings(String actor)`; `AppSettingsDto updateSettings(String actor, AppSettingsDto)`; `AppSettingsDto(String dateFormat,int rejectedRetentionDays,boolean rejectedCleanupEnabled)`; Super User only else `security.exception`-style: use `org.springframework.security.access.AccessDeniedException`; invalid pattern/negative days -> `IllegalArgumentException`. Defaults: `yyyy-MM-dd HH:mm`, 30, false.
`document.RejectedDocumentCleanupJob`: `int runCleanup()` returns number deleted (also what the schedule calls); method annotated `@Scheduled` with cron property `doc4ai.cleanup.cron` (default `0 0 3 * * *`) - test via reflection that a `@Scheduled` method exists. Audit action `REJECTED_CLEANUP` with details containing the count.
Audit action names: `MCP_TOKEN_CREATE`, `MCP_TOKEN_REVOKE`, `SETTINGS_UPDATE`.

## Data rules
Rejected-doc setup: create doc in APPROVAL workspace, `rejectDocument`, `chooseRejectedDisposition(DELETE_AFTER_RETENTION)`; control age with the test `Clock` (rejectedAt comes from clock/now at rejection). Boundary: exactly retention days elapsed -> deleted; 1 second before -> kept.
User deactivate/delete via `user.UserService.deactivateUser/deleteUser(actor,id)`.

## Return
Standard report: status, test files, outcome->test map, red-state result.
