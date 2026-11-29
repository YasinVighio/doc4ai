# Test Cases - Foundation (bootstrap, users, groups, permissions, auth, audit)
Outcomes covered: OUT-1..OUT-30

Note: there is no UI or REST API for users, groups, permissions or audit yet. Those outcomes (OUT-11..OUT-24, 26, 28, 29) cannot be reached by hand; they are covered by the automated suite in TC-017.

Common setup
- Start command: `./mvnw spring-boot:run` from the project folder (Java 25). Prod: add `-Dspring-boot.run.profiles=prod`.
- Dev uses PostgreSQL at `localhost:5432`, database `doc4ai`, user `doc4ai`, password `doc4ai-dev` (empty database must exist).
- Dev Super User: username `admin`, password `ChangeMe-Dev-1`.
- App address: `http://localhost:8080`.
- "DB tool" = any PostgreSQL client (e.g. psql).

## TC-001 - Dev profile is the default
Outcome: OUT-1 | Type: Positive | Priority: High
Preconditions: PostgreSQL dev database reachable; no `SPRING_PROFILES_ACTIVE` set.
Steps:
1. Start the app without any profile option.
2. Read the startup log.
Expected result: Log line says `The following 1 profile is active: "dev"`. No console prompts appear.

## TC-002 - Dev Super User is created and can log in
Outcome: OUT-2, OUT-9, OUT-25 | Type: Positive | Priority: High
Preconditions: Empty dev database.
Steps:
1. Start the app (dev).
2. In the DB tool, list the tables.
3. Open `http://localhost:8080/login` in a browser.
4. Enter username `admin` and password `ChangeMe-Dev-1`, click "Sign in".
Expected result: Step 2: application tables exist plus the Liquibase table `databasechangelog`. Step 4: login succeeds and you leave the login page (a 404 page on `/` is fine, no UI exists yet; no "Bad credentials" message).

## TC-003 - Dev start is repeatable (no duplicate Super User)
Outcome: OUT-3, OUT-9 | Type: Boundary | Priority: High
Preconditions: TC-002 done.
Steps:
1. Stop the app.
2. Start the app again (dev).
3. In the DB tool, count users with username `admin`.
Expected result: App starts without errors. Exactly one `admin` user exists.

## TC-004 - Password is stored hashed
Outcome: OUT-10 | Type: Positive | Priority: High
Preconditions: TC-002 done.
Steps:
1. In the DB tool, view the password column of user `admin`.
Expected result: Value is not `ChangeMe-Dev-1`; it is a long hashed text (starts with `$2`).

## TC-005 - Wrong password and unknown user give the same error
Outcome: OUT-25 | Type: Negative | Priority: High
Preconditions: App running (dev).
Steps:
1. Open `http://localhost:8080/login`.
2. Enter `admin` and password `wrong`, click "Sign in". Note the message.
3. Enter `nobody` and password `wrong`, click "Sign in". Note the message.
Expected result: Both stay on the login page with the same message ("Bad credentials"). Nothing reveals whether the username exists.

## TC-006 - Prod: all database variables supplied, no DB prompts
Outcome: OUT-4 | Type: Positive | Priority: High
Preconditions: Reachable PostgreSQL.
Test data: `POSTGRES_DB_URL=jdbc:postgresql://localhost:5432/doc4ai`, `POSTGRES_DB_USER=doc4ai`, `POSTGRES_DB_PWD=doc4ai-dev`.
Steps:
1. Set the three variables in the terminal.
2. Start the app in prod.
Expected result: No database prompts. Console goes straight to `Super User username: `.

## TC-007 - Prod: only missing database values are prompted
Outcome: OUT-4 | Type: Positive | Priority: High
Preconditions: As TC-006.
Steps:
1. Set only `POSTGRES_DB_URL` and `POSTGRES_DB_USER`; make sure `POSTGRES_DB_PWD` is not set.
2. Start the app in prod.
3. Enter the correct database password at the prompt.
4. Stop the app. Set only `POSTGRES_DB_USER` and `POSTGRES_DB_PWD`, unset the URL, and start again.
Expected result: Step 2: only `PostgreSQL database password (POSTGRES_DB_PWD): ` is asked, typed characters are not shown, then the Super User prompts follow. Step 4: only `PostgreSQL database URL (POSTGRES_DB_URL): ` is asked.

## TC-008 - Prod: Super User is always prompted and created
Outcome: OUT-6 | Type: Positive | Priority: High
Preconditions: Prod with working DB variables; no Super User yet in the database.
Test data: username `root`, password `Prod-Pass-1`.
Steps:
1. Start the app in prod.
2. At `Super User username: ` enter `root`.
3. At `Super User password: ` enter `Prod-Pass-1` (nothing is shown while typing).
4. Wait for startup to finish.
5. Sign in at `/login` as `root` / `Prod-Pass-1`.
6. Stop the app, start again in prod, and press Enter on an empty username.
Expected result: Startup completes; login works. Step 6: the prompt repeats as `Super User username (required): `. The same applies to an empty password: `Super User password (required): `.

## TC-009 - Prod: existing Super User password is replaced
Outcome: OUT-7 | Type: Positive | Priority: High
Preconditions: TC-008 done.
Test data: username `root`, new password `Prod-Pass-2`.
Steps:
1. Start the app in prod.
2. Enter `root` and `Prod-Pass-2` at the prompts.
3. Sign in at `/login` as `root` / `Prod-Pass-2`.
4. Sign out, then sign in as `root` / `Prod-Pass-1`.
Expected result: Step 3 succeeds. Step 4 fails with "Bad credentials". Only one `root` user in the DB.

## TC-010 - Prod: bad database settings abort startup safely
Outcome: OUT-5 | Type: Negative | Priority: High
Preconditions: Prod start.
Test data: `POSTGRES_DB_PWD=SecretWrong123` (wrong), other two correct. Note the state of the database beforehand.
Steps:
1. Set the variables and start the app in prod.
2. Read the console and log.
Expected result: App stops with: "Cannot connect to the PostgreSQL database: check POSTGRES_DB_URL, POSTGRES_DB_USER and POSTGRES_DB_PWD, and that the database is reachable". `SecretWrong123` appears nowhere in the output. No Super User prompt is shown and the database is unchanged.

## TC-011 - Prod: prompts work without a real console
Outcome: OUT-8 | Type: Boundary | Priority: Medium
Preconditions: Prod with all three DB variables set.
Steps:
1. Run `printf 'root\nProd-Pass-3\n' | ./mvnw spring-boot:run -Dspring-boot.run.profiles=prod`.
2. Read the output.
3. Sign in at `/login` as `root` / `Prod-Pass-3`.
Expected result: Prompts `Super User username: ` and `Super User password: ` appear and are answered from the pipe. `Prod-Pass-3` is not printed in the output or log. Login works.

## TC-012 - Prod: input closed before a value is entered
Outcome: OUT-8 | Type: Negative | Priority: Low
Preconditions: Prod with all three DB variables set.
Steps:
1. Run `./mvnw spring-boot:run -Dspring-boot.run.profiles=prod < /dev/null`.
Expected result: Startup stops with "Console input was closed before a value was entered".

## TC-013 - Actuator: anonymous access denied
Outcome: OUT-27 | Type: Permission | Priority: High
Preconditions: App running (dev).
Steps:
1. Run `curl -i http://localhost:8080/actuator/health`.
2. Repeat for `/actuator/metrics`, `/actuator/threaddump`, `/actuator/heapdump`.
Expected result: Each returns status 401.

## TC-014 - Actuator: Super User allowed
Outcome: OUT-27 | Type: Permission | Priority: High
Preconditions: App running (dev).
Steps:
1. Run `curl -i -u admin:ChangeMe-Dev-1 http://localhost:8080/actuator/health`.
2. Repeat for `/actuator/metrics` and `/actuator/threaddump`.
3. Run `curl -s -o /dev/null -w "%{http_code}" -u admin:ChangeMe-Dev-1 http://localhost:8080/actuator/heapdump` and stop it after the status appears (do not keep the file).
4. Run `curl -i -u admin:wrong http://localhost:8080/actuator/health`.
Expected result: Steps 1-3 return 200 (health body contains `"status":"UP"`). Step 4 returns 401.

## TC-015 - Actuator: non-Super User denied
Outcome: OUT-27 | Type: Permission | Priority: High
Preconditions: A regular (non-Super User) account. The app cannot create one yet, so by hand this needs a developer-inserted account; otherwise rely on TC-017.
Steps:
1. Run `curl -i -u <user>:<password> http://localhost:8080/actuator/health`.
Expected result: Status 403.

## TC-016 - Database schema comes from migrations only
Outcome: OUT-9 | Type: Positive | Priority: Medium
Preconditions: Empty dev database.
Steps:
1. Start the app (dev).
2. In the DB tool, list rows in `databasechangelog`.
Expected result: At least one row for the foundation changelog (`001-foundation.yaml`). The startup log mentions Liquibase running changesets.

## TC-017 - Automated suite covers outcomes with no manual entry point
Outcome: OUT-11..OUT-24, OUT-26, OUT-28, OUT-29, OUT-30 | Type: Regression | Priority: High
Preconditions: Java 25; no database needed (tests use an in-memory database).
Steps:
1. Run `./mvnw test` in the project folder.
2. Read the result summary.
Expected result: "BUILD SUCCESS", no failures or errors. `Doc4aiApplicationTests` (context loads) passes. Test classes exist for audit, bootstrap, group, security and user.

## Coverage
| Outcome | Test cases |
|---------|-----------|
| OUT-1 | TC-001 |
| OUT-2 | TC-002 |
| OUT-3 | TC-003 |
| OUT-4 | TC-006, TC-007 |
| OUT-5 | TC-010 |
| OUT-6 | TC-008 |
| OUT-7 | TC-009 |
| OUT-8 | TC-011, TC-012 |
| OUT-9 | TC-002, TC-003, TC-016 |
| OUT-10 | TC-004 |
| OUT-11 to OUT-24 | TC-017 (automated only; OUT-21/OUT-24 login effects partly seen in TC-005, TC-009) |
| OUT-25 | TC-002, TC-005 |
| OUT-26 | TC-017 |
| OUT-27 | TC-013, TC-014, TC-015 |
| OUT-28, OUT-29 | TC-017 |
| OUT-30 | TC-017 |
