# JUnit brief - Phase 4a (backend: P4-1..P4-15)
Outcomes: `.ai-work/phase4/outcomes.md`. Expected values from outcomes only. Style/setup: `src/test/java/org/codekraken/doc4ai/token/McpTokenServiceTests.java`, `Phase3TestSupport`. JAVA_HOME=~/.jdks/openjdk-25.0.2, `./mvnw`. Skills: java, spring-boot, mcp, web-security.
Existing contracts to reuse: UserService.deactivateUser/deleteUser, McpTokenService.validate, DocumentService/WorkspaceService/DocGroupService (see `.ai-work/phase2/junit-brief.md`), DocumentSearchService.searchByTags, SettingsService, AuditService, RejectedDocumentCleanupJob, ProdBootstrap + tests in `src/test/java/org/codekraken/doc4ai/bootstrap`.
New contracts you may define (document them in your report, keep names simple, implementer must follow your tests):
- `notification.NotificationService`: `List<NotificationDto> list(actor)`, `long unreadCount(actor)`, `void markRead(actor,long id)`; notifications created as side effects of existing services (P4-7).
- `user.UserService.reactivateUser(actor,id)` (Super User only); deactivated login fails via the existing authentication path (see security tests).
- `user.UserService.resetPassword(actor,long userId,String newPassword)`; `user.UserService.searchUsers(actor,String query)` (<=10).
- `settings.DateFormatter.format(Instant)` using configured pattern.
- MCP: test with MockMvc/HTTP against the MCP endpoint and by calling the tool beans; tools registered by name (P4-2); if the Spring AI MCP starter cannot be used on Boot 4.2, report NEEDS_CLARIFICATION.
- Audit immutability (P4-11): no public update/delete methods on AuditLogRepository/AuditService (reflection) and entity has no setters.
Return standard report.
