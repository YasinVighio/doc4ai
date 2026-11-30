# implementer-brief - mysql-support
Make all new and existing tests pass; do not edit tests. Outcomes: .ai-work/mysql-support/outcomes.md (read Then-statements; ignore nothing). Contracts: .ai-work/mysql-support/junit-brief.md "Contracts" section (must match exactly). Tests: src/test/java/org/codekraken/doc4ai/bootstrap/ and any new test files reported by junit-writer.

## Required behaviour (one line each)
- OUT-1/2/18 Dev vendor from `doc4ai.database.vendor` in application-dev.yml; add MySQL JDBC driver to pom; Hibernate dialect auto-detected; no dev DB auto-create.
- OUT-3/4/5 Prod vendor from `DB_VENDOR` else prompt "1. Postgres 2. MySQL" (re-prompt on invalid); invalid env value -> BootstrapException.
- OUT-6 Validate connection to the server before anything else; message has no secrets and names DB_URL/DB_USER/DB_PWD; startup exits (existing EnvironmentPostProcessor behaviour).
- OUT-7/8/9/10 Provision DB when absent via maintenance DB; never recreate; validate name `[A-Za-z0-9_]+` and quote identifiers; Postgres `CREATE DATABASE`, MySQL `CREATE DATABASE ... CHARACTER SET utf8mb4`.
- OUT-11..16 Super User prompt flow as in junit-brief; add `UserService.superUserExists()` / `resetSuperUser(...)` (user/UserService.java:124 has `ensureSuperUser`); keep username uniqueness and audit/password-hash rules already used there; secrets via `ConsoleInput.readSecret`, never logged.
- OUT-17 Schema must work on both vendors: changelogs src/main/resources/db/changelog/changes/001-004 use `timestamp with time zone` (MySQL: use a portable Liquibase type / `dbms`-specific mapping, e.g. `${timestamp.type}` property per dbms, without changing Postgres schema or editing already-applied changesets' checksums on Postgres - use property-based change that resolves to the same SQL on Postgres). Check reserved words, index/length limits (utf8mb4 index key length), boolean/identity types.

## Affected files
bootstrap/ProdDatabaseSettingsResolver.java, JdbcDatabaseConnectionValidator.java (message + vendor-agnostic, validate against server maintenance URL), ProdDatabaseEnvironmentPostProcessor.java (also set driver class / vendor; call provisioner), ProdBootstrap.java, SuperUserPrompt.java, ProdSuperUserInitializer.java, dto/DatabaseSettings.java; new DatabaseVendor, DatabaseProvisioner, JdbcDatabaseProvisioner; user/UserService.java; pom.xml; application-dev.yml; docs/fsd.md#22 and docs/brd.md tech-stack + README env var docs (POSTGRES_DB_* -> DB_*).

## Constraints
- Only Postgres and MySQL. No secrets in logs/messages. Do not change public REST/UI behaviour. Test profile (H2 MODE=PostgreSQL) must keep working. Testcontainers test deps may be added to pom (test scope) if junit-writer used them.
- Out of scope: dev DB auto-create, other vendors, data migration between vendors.
- Skills: java, spring-boot, spring-data-jpa, postgresql, mysql, web-security.
