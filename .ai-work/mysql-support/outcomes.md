# Outcomes - MySQL support, prod vendor selection, DB auto-create, Super User reset prompt
Sources: docs/brd.md (BR-16, tech stack), docs/fsd.md#22 (Bootstrap), developer request (BRD/FSD to be updated)
Context: Spring Boot 4.2.0, Liquibase, H2 tests (MODE=PostgreSQL). Existing: bootstrap/ProdDatabaseSettingsResolver.java, JdbcDatabaseConnectionValidator.java, ProdDatabaseEnvironmentPostProcessor.java, SuperUserPrompt.java, ProdSuperUserInitializer.java, DevSuperUserInitializer.java, DatabaseSettings.java; UserService.ensureSuperUser (user/UserService.java:124); application-dev.yml; changelogs use `timestamp with time zone` (MySQL risk).
Assumptions:
- A1 Only Postgres and MySQL supported.
- A2 Vendor-neutral env vars: DB_VENDOR (postgres|mysql), DB_URL, DB_USER, DB_PWD. POSTGRES_DB_* are replaced.
- A3 Dev vendor set in application-dev.yml (`doc4ai.database.vendor`); dev does not auto-create DB.
- A4 DB auto-create is prod only, same credentials, via the server's maintenance DB (postgres / none for MySQL).
- A5 "Reset" replaces the existing Super User's username and password.
- A6 Non-interactive prod with missing values fails with an actionable message.

| ID | Outcome | Given / When / Then | Source | Kind |
|---|---|---|---|---|
| OUT-1 | Dev vendor from yml | Given dev vendor=mysql / When app starts / Then MySQL is used | Dev | happy |
| OUT-2 | Dev Postgres unchanged | Given vendor=postgres / When starts / Then as today | Dev | regression |
| OUT-3 | Prod vendor from DB_VENDOR | Given DB_VENDOR=mysql or postgres / When prod starts / Then no vendor prompt | Dev | happy |
| OUT-4 | Prod vendor prompted | Given DB_VENDOR unset / When starts / Then "1. Postgres 2. MySQL" asked and choice used | Dev | happy |
| OUT-5 | Invalid vendor | Given DB_VENDOR=oracle / Then clear error; given bad prompt answer / Then re-prompt | Dev | negative |
| OUT-6 | Connection failure | Given unreachable server or bad credentials / When starts / Then actionable message without secrets, exit | FSD#22.3 | negative |
| OUT-7 | DB created if missing | Given reachable server and db absent (e.g. localhost:1234/test_db_doc4ai) / When starts / Then db created | Dev | happy |
| OUT-8 | Existing DB untouched | Given db exists / Then not recreated | Dev | regression |
| OUT-9 | DB creation fails | Given no privilege / Then clear error, exit | Dev | negative |
| OUT-10 | Unsafe db name | Given db name with unsafe chars / Then rejected, no SQL run | Security | negative |
| OUT-11 | No Super User -> create | Given none exists / When prod starts / Then prompted for username+password and created | Dev | happy |
| OUT-12 | Super User exists -> ask | Given exists / Then asked "Reset admin username and password?" | Dev | happy |
| OUT-13 | Reset yes | Given yes / When new username+password entered / Then credentials replaced | Dev | happy |
| OUT-14 | Reset no | Given no / Then unchanged, no credentials asked | Dev | happy |
| OUT-15 | Blank input | Given blank username/password / Then re-prompted; secrets never printed/logged | FSD#22.5 | negative |
| OUT-16 | No console | Given no console and a prompt needed / Then clear error naming the env var or interactive need | FSD#22.3 | negative |
| OUT-17 | Schema parity | Given Postgres or MySQL / When Liquibase runs / Then all tables created and app data operations work | Dev | happy |
| OUT-18 | Dev Super User unchanged | Given dev yml credentials / Then ensured as today | FSD#22.2 | regression |

## Change 2 (developer): server address and database name are separate
- A2 revised: env vars DB_VENDOR, DB_URL (server host:port only, e.g. localhost:1234; an optional `jdbc:<vendor>://` prefix is tolerated, a trailing database path is not), DB_NAME, DB_USER, DB_PWD. The JDBC URL is built from vendor + DB_URL + DB_NAME.
- Prompt order when missing: vendor, URL, DB name, user, password.

| ID | Outcome | Given / When / Then | Kind |
|---|---|---|---|
| OUT-19 | JDBC URL built | Given vendor, DB_URL=localhost:1234, DB_NAME=test_db_doc4ai / When prod starts / Then datasource URL targets that server and database for the vendor | happy |
| OUT-20 | DB name from env or prompt | Given DB_NAME unset / Then operator is asked for it separately; blank re-prompts | happy |
| OUT-21 | No console for DB_NAME | Given no console and DB_NAME unset / Then message names DB_NAME | negative |
| OUT-22 | Malformed server address | Given DB_URL empty/with spaces or containing a database path / Then clear error naming DB_URL | negative |
OUT-7..10 now use DB_NAME (OUT-10 unsafe-name check applies to DB_NAME; the validate/create sequence is unchanged).

## Change 3 (developer): dev JDBC URL is derived, not written by hand
- A3 revised: application-dev.yml holds `doc4ai.database.vendor`, `doc4ai.database.url` (host:port), `doc4ai.database.name`, `doc4ai.database.username`, `doc4ai.database.password`. No `spring.datasource.*` in the shipped dev yml; the datasource URL, username and password are derived the same way as prod (`DatabaseSettings.jdbcUrl()`). Other profiles (test with H2) that define spring.datasource directly and no `doc4ai.database.*` are unaffected. Dev still never auto-creates the DB.

| ID | Outcome | Given / When / Then | Kind |
|---|---|---|---|
| OUT-23 | Dev URL derived | Given dev yml vendor=mysql, url=localhost:3306, name=doc4ai / When dev starts / Then datasource URL is jdbc:mysql://localhost:3306/doc4ai (vendor postgres -> jdbc:postgresql://...) | happy |
| OUT-24 | Dev config invalid | Given dev vendor missing/unsupported, or url/name malformed / Then startup fails with a clear message naming the property, no password shown | negative |
| OUT-25 | No dev config | Given no doc4ai.database.* (e.g. test profile) / Then existing spring.datasource.* is left untouched | regression |
OUT-1/2 are now satisfied through the derived URL.
OUT-25 extended: an explicitly configured `spring.datasource.url` always wins over the derived one (tests keep H2 through src/test/resources/config/application-dev.yml, which is merged over the shipped dev yml).
