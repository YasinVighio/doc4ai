# junit-brief - mysql-support
Outcomes: .ai-work/mysql-support/outcomes.md (OUT-1..OUT-18 with Given/When/Then; includes assumptions A1-A6). Expected values come from the outcomes, never from the implementation.

## Contracts (names only; tests may call these)
Package `org.codekraken.doc4ai.bootstrap` (+ `.dto`, `.exception`):
- `enum DatabaseVendor { POSTGRES, MYSQL }` (dto): `static DatabaseVendor fromValue(String)` accepts "postgres"/"mysql" case-insensitive, else throws `BootstrapException`; `static DatabaseVendor fromChoice(String)` maps "1"->POSTGRES, "2"->MYSQL, else throws `BootstrapException`.
- `record DatabaseSettings(DatabaseVendor vendor, String url, String user, String password)`; toString never shows the password.
- `ProdDatabaseSettingsResolver.resolve(Map<String,String> env, ConsoleInput in)` -> `DatabaseSettings`. Env keys: `DB_VENDOR`, `DB_URL`, `DB_USER`, `DB_PWD`. Vendor prompt text must contain "1" + "Postgres" and "2" + "MySQL"; invalid answer re-prompts; invalid DB_VENDOR throws `BootstrapException`.
- `interface DatabaseProvisioner { void ensureDatabaseExists(DatabaseSettings s); }` (throws `BootstrapException`, no secrets in message); impl `JdbcDatabaseProvisioner` (connects to the server's maintenance DB: postgres -> `postgres`, mysql -> no schema; checks existence; creates only if absent; rejects db names not matching `[A-Za-z0-9_]+` before running any SQL).
- `ProdBootstrap(ConsoleInput, DatabaseConnectionValidator, DatabaseProvisioner, UserService).run(Map env)` -> `DatabaseSettings`. Order: resolve -> validate connection -> ensure database -> Super User prompt. Connection is validated against the server (not the target DB) so a missing DB does not fail validation.
- `UserService`: `boolean superUserExists()`, `void resetSuperUser(String newUsername, String newPassword)` (replaces username and password of the existing Super User), existing `ensureSuperUser(username, password)` creates when absent.
- Super User prompt flow (via `ProdBootstrap.run`): none exists -> ask username (line) + password (secret) -> create. Exists -> ask a yes/no line prompt containing "reset"; "y"/"yes" (case-insens.) -> ask new username + password -> replace; "n"/"no" -> nothing else asked; other answer -> ask again.
- Dev: property `doc4ai.database.vendor` (postgres|mysql) in application-dev.yml.

## Test data / rules
- Fake `DatabaseConnectionValidator` / `DatabaseProvisioner` lambdas/records for flow tests; `ScriptedConsoleInput` (src/test/.../bootstrap/ScriptedConsoleInput.java) for console.
- Passwords like "DbSecretPwd#1" must never appear in exception messages or captured output.
- Real-DB tests (OUT-7, OUT-8, OUT-9, OUT-17, OUT-1): use Testcontainers for postgres and mysql, annotated to skip when Docker is unavailable (`@Testcontainers(disabledWithoutDocker = true)`). OUT-9: use a non-privileged DB user. OUT-17: run Liquibase master changelog on each container and assert all tables exist.
- Dev vendor tests (OUT-1/2/18) can use property/profile-level tests without a container where possible.

## Location / style
- src/test/java/org/codekraken/doc4ai/bootstrap/ ; copy style from ProdBootstrapTests.java, ProdDatabaseSettingsResolverTests.java (AssertJ, @DisplayName "OUT-n: ...").
- Existing tests using `POSTGRES_DB_*` / the old 3-arg `DatabaseSettings` / 3-arg `ProdBootstrap` / "always prompt, update password" must be updated to the new outcomes (OUT-11..14), not deleted.
- Skills: java, spring-boot, postgresql, mysql, spring-data-jpa.
- Tests must be red for the right reason (missing classes/behaviour), not compile-only noise beyond the contracts above.
