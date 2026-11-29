# JUnit brief - Foundation
Outcomes (IDs + Given/When/Then, approved): `.ai-work/foundation/outcomes.md` (OUT-1..OUT-30 and Assumptions). Expected values come from outcomes, never from implementation.

## Environment
- Java 25 at `~/.jdks/openjdk-25.0.2` (set JAVA_HOME). Spring Boot 4.2.0, Maven `./mvnw`.
- Base package `org.codekraken.doc4ai`; tests under `src/test/java/org/codekraken/doc4ai/` mirroring main. (Ignore "agenthub" in working-standards 8.)
- Existing test: `src/test/java/org/codekraken/doc4ai/Doc4aiApplicationTests.java` (OUT-30 regression, keep).
- Tests use `test` profile + in-memory H2 (PostgreSQL mode) + Liquibase on startup. Developer approved new deps (implementer adds them; you may add spring-boot-starter-test-style test deps only via pom if absent: spring-security-test, h2).
- Skills: java, spring-boot, web-security, spring-data-jpa. Load only these.

## Contracts (tests may call exactly these; implementer must match)
Entities/permissions are strings. Permission = (entity, action). Admin catalogue used by the system:
USER: CREATE, UPDATE, DEACTIVATE, DELETE, RESET_PASSWORD; USER_GROUP: CREATE, UPDATE, DELETE; AUDIT_LOG: VIEW.
(`actor` args are usernames of the acting user.)

`user.UserService`
- `UserSummary createUser(String actor, String name, String username, String rawPassword)`
- `void deactivateUser(String actor, long userId)` / `void deleteUser(String actor, long userId)`
- `void updatePassword(String actor, long userId, String newRawPassword)`
- `List<UserSummary> searchUsers(String text)` (max 10; name or username, case-insensitive, partial)
- `void ensureSuperUser(String username, String rawPassword)` (create if absent, else update password)
- `UserSummary` record: `long id, String name, String username, boolean active, boolean superUser`
- Exceptions: `org.springframework.security.access.AccessDeniedException` (no permission), `user.DuplicateUsernameException`, `user.SuperUserProtectedException`, `user.UserNotFoundException`.

`group.UserGroupService`
- `GroupSummary createGroup(String actor, String name)`; `void grantPermission(String actor, long groupId, String entity, String action)`; `void revokePermission(...same...)`
- `void addUser(String actor, long groupId, long userId)`; `void removeUser(String actor, long groupId, long userId)`
- `void deleteGroup(String actor, long groupId)`; throws `group.GroupHasMembersException` (message tells deleter to move users first) when members exist and no group named exactly `Default View Only` exists.
- `Set<Long> memberIds(long groupId)`, `Set<String> permissionsOf(long groupId)` (format `ENTITY:ACTION`), `Optional<GroupSummary> findByName(String)`.
- `GroupSummary` record: `long id, String name`.

`security.PermissionService`: `boolean isAllowed(String username, String entity, String action)` (super user: always true).

`audit.AuditService`: `List<AuditRecord> findAll(String actor)` (needs AUDIT_LOG:VIEW else AccessDeniedException).
`AuditRecord` record: `String actor, String action, String targetType, String targetId, java.time.Instant createdAt, String details`.
Audit action names: USER_CREATED, USER_DEACTIVATED, USER_DELETED, USER_PASSWORD_RESET, GROUP_CREATED, GROUP_DELETED, GROUP_MEMBER_ADDED, GROUP_MEMBER_REMOVED, PERMISSION_GRANTED, PERMISSION_REVOKED. (USER_UPDATED/GROUP_UPDATED reserved, not tested.)

Authentication: standard Spring `AuthenticationManager` bean; `BadCredentialsException` for wrong password AND unknown user; `DisabledException` (or any `AuthenticationException`) for deactivated user. Sessions: Spring `SessionRegistry` bean; after deactivate/delete all sessions of user are expired.

Bootstrap (`bootstrap` package):
- `ConsoleInput` interface: `String readLine(String prompt)`, `char[] readSecret(String prompt)`; `ConsoleInput` implementation `StdConsoleInput` falls back to Scanner when `System.console()` is null.
- `DatabaseSettings` record: `String url, String user, String password`.
- `ProdDatabaseSettingsResolver.resolve(Map<String,String> env, ConsoleInput in)` -> DatabaseSettings; keys `POSTGRES_DB_URL`, `POSTGRES_DB_USER`, `POSTGRES_DB_PWD`; prompts only for missing/blank ones.
- `DatabaseConnectionValidator` interface `void validate(DatabaseSettings s)` throws `bootstrap.BootstrapException` (message clear, must NOT contain password); `ProdBootstrap(ConsoleInput in, DatabaseConnectionValidator v, UserService users)` with `DatabaseSettings run(Map<String,String> env)`: resolve, validate (on failure throw, and do NOT prompt for SU nor call users), then always prompt SU username + secret password and call `users.ensureSuperUser`.
- Dev: properties `doc4ai.superuser.username`, `doc4ai.superuser.password` (in `application-dev.yml`) -> ApplicationRunner `DevSuperUserInitializer` calling `ensureSuperUser`. Test via property overrides with `@SpringBootTest(properties=...)`.
- OUT-1: `Environment.getDefaultProfiles()` contains `dev` when no profile configured (assert on loaded application.yaml `spring.profiles.default`).

HTTP/Actuator: HTTP Basic accepted for `/actuator/**`; endpoints `health`, `metrics`, `threaddump`, `heapdump` (exposed); anonymous -> 401, non-SU -> 403, SU -> 200 (do not request heapdump content as SU; assert 401/403 for others only). Use MockMvc.

## Test data/rules
- Regular users are created via `createUser` by SU; give them permissions via group grants. Passwords >= 8 chars.
- Secrets: assert captured log output (e.g. OutputCaptureExtension) does not contain password strings (OUT-5, OUT-8, OUT-24).
- OUT-9: after context start, Liquibase `DATABASECHANGELOG` has rows; `spring.jpa.hibernate.ddl-auto` is `none`/`validate`.
- OUT-10: raw `password_hash` column (JdbcTemplate on table `app_user`, column `password_hash`) != raw password.
- OUT-26 boundary: 12 users matching "John" -> exactly 10 returned.
- Every outcome needs at least one test; tests must fail red for the right reason (compile failures alone are not acceptable as the final red evidence: add minimal stubs only if the implementer brief says so; otherwise report red as compile errors against missing contract types).
