# Test Cases - MySQL support, prod vendor selection, DB auto-create, Super User reset prompt
Outcomes covered: OUT-1..OUT-18

Common setup
- Build once: `./mvnw clean package -DskipTests` gives `target/doc4ai-0.0.1-SNAPSHOT.jar`.
- Prod start command (run from an interactive terminal): `java -jar target/doc4ai-0.0.1-SNAPSHOT.jar --spring.profiles.active=prod`
- Prod environment variables: `DB_VENDOR`, `DB_URL` (server `host:port` only), `DB_NAME`, `DB_USER`, `DB_PWD`.
- A local PostgreSQL server (port 5432) and a local MySQL server (port 3306) are available, each with an admin user that may create databases. Below, `<pg_user>/<pg_pwd>` and `<my_user>/<my_pwd>` mean those users.
- "Login page" = http://localhost:8080/login [verify URL].

## TC-001 - Dev start on MySQL
Outcome: OUT-1 | Type: Positive | Priority: High
Preconditions: MySQL running; empty database `doc4ai` exists on it.
Test data: In `application-dev.yml` set `doc4ai.database.vendor` to `mysql`, `doc4ai.database.url` to `localhost:3306`, `doc4ai.database.name` to `doc4ai`, and `doc4ai.database.username` and `doc4ai.database.password` to the MySQL user. Do not add any `spring.datasource.*` property.
Steps:
1. Start the application with the dev profile (default).
2. Wait for startup to finish.
3. In MySQL, list the tables of database `doc4ai`.
Expected result: Application starts without errors. Tables exist in MySQL (including the Liquibase tables). No tables were created in PostgreSQL by this run.
Cleanup: Restore `application-dev.yml`.

## TC-002 - Dev start on PostgreSQL (unchanged)
Outcome: OUT-2 | Type: Positive | Priority: High
Preconditions: PostgreSQL running with database `doc4ai`; `application-dev.yml` as committed (`vendor: postgres`).
Steps:
1. Start the application with the dev profile.
2. Open the login page.
Expected result: Application starts normally on PostgreSQL and the login page opens.

## TC-003 - Dev Super User unchanged
Outcome: OUT-18 | Type: Regression | Priority: Medium
Preconditions: As TC-002; yml has Super User `admin` / `admin`.
Steps:
1. Start the application with the dev profile. No question is asked in the console.
2. Log in with username `admin`, password `admin`.
3. Stop, change the yml Super User password to `admin2`, start again.
4. Log in with `admin` / `admin2`.
Expected result: No console prompts. Step 2 login succeeds. After step 3, login with the yml values works (behaviour as before this change).
Cleanup: Restore yml.

## TC-004 - Prod vendor from DB_VENDOR (mysql)
Outcome: OUT-3 | Type: Positive | Priority: High
Preconditions: MySQL running; database `doc4ai_t4` exists.
Test data: `DB_VENDOR=mysql`, `DB_URL=localhost:3306`, `DB_NAME=doc4ai_t4`, `DB_USER=<my_user>`, `DB_PWD=<my_pwd>`.
Steps:
1. Set the four variables and start in prod.
2. Watch the console.
Expected result: No question about the database vendor, URL, user or password. The console goes straight to the Super User questions.
Cleanup: Stop the application.

## TC-005 - Prod vendor from DB_VENDOR (postgres, upper case)
Outcome: OUT-3 | Type: Positive | Priority: Medium
Preconditions: PostgreSQL running.
Test data: `DB_VENDOR=POSTGRES`, `DB_URL=localhost:5432`, `DB_NAME=doc4ai_t5`, `DB_USER=<pg_user>`, `DB_PWD=<pg_pwd>`.
Steps:
1. Set the variables and start in prod.
Expected result: No vendor question; startup continues to the Super User questions.

## TC-006 - Prod vendor asked when DB_VENDOR is missing
Outcome: OUT-4 | Type: Positive | Priority: High
Preconditions: `DB_VENDOR` not set; `DB_URL`, `DB_NAME`, `DB_USER`, `DB_PWD` set for MySQL (as TC-004).
Steps:
1. Start in prod.
2. Read the question shown.
3. Type `2` and press Enter.
Expected result: Console shows `Database vendor (DB_VENDOR): 1. Postgres 2. MySQL:`. After `2`, MySQL is used (startup continues to Super User questions and tables appear in MySQL). Repeat with `1` and PostgreSQL variables: PostgreSQL is used.

## TC-007 - Invalid DB_VENDOR value
Outcome: OUT-5 | Type: Negative | Priority: High
Test data: `DB_VENDOR=oracle`, other variables valid.
Steps:
1. Start in prod.
Expected result: Application stops with message `Unsupported DB_VENDOR value; use postgres or mysql`. No prompt for the vendor appears and no database is touched.

## TC-008 - Invalid vendor answer is re-asked
Outcome: OUT-5 | Type: Negative | Priority: High
Preconditions: `DB_VENDOR` not set.
Steps:
1. Start in prod.
2. At the vendor question type `3` and press Enter.
3. At the repeated question type `abc` and press Enter.
4. At the repeated question type `1` and press Enter.
Expected result: The vendor question is shown again after steps 2 and 3 (application does not exit). After `1`, startup continues with Postgres.

## TC-009 - Unreachable server
Outcome: OUT-6 | Type: Negative | Priority: High
Test data: `DB_VENDOR=postgres`, `DB_URL=localhost:1234`, `DB_NAME=doc4ai`, valid user and password `SecretPwd123`. Repeat with `mysql`.
Steps:
1. Start in prod.
Expected result: Application stops with `Cannot connect to the database server: check DB_URL, DB_NAME, DB_USER and DB_PWD, and that the server is reachable`. The password `SecretPwd123` appears nowhere in the console or log. No Super User questions are asked.

## TC-010 - Wrong credentials
Outcome: OUT-6 | Type: Negative | Priority: High
Preconditions: Server running.
Test data: Valid URL, `DB_USER=<valid>`, `DB_PWD=WrongPwd999`. Run for both Postgres and MySQL.
Steps:
1. Start in prod.
Expected result: Same message as TC-009; `WrongPwd999` not printed or logged; application exits.

## TC-011 - Database created when missing (MySQL)
Outcome: OUT-7 | Type: Positive | Priority: High
Preconditions: MySQL running; database `test_db_doc4ai` does not exist (check with `SHOW DATABASES`).
Test data: `DB_VENDOR=mysql`, `DB_URL=localhost:3306`, `DB_NAME=test_db_doc4ai`, MySQL admin credentials.
Steps:
1. Start in prod.
2. Answer the Super User questions (see TC-016).
3. Wait for startup, then run `SHOW DATABASES` and list tables of `test_db_doc4ai`.
Expected result: Database `test_db_doc4ai` now exists and contains the application tables. Application is running.
Cleanup: Drop `test_db_doc4ai`.

## TC-012 - Database created when missing (PostgreSQL)
Outcome: OUT-7 | Type: Positive | Priority: High
Preconditions: PostgreSQL running; database `test_db_doc4ai` does not exist.
Test data: `DB_VENDOR=postgres`, `DB_URL=localhost:5432`, `DB_NAME=test_db_doc4ai`, PostgreSQL admin credentials.
Steps: As TC-011 using PostgreSQL (list databases with `\l`).
Expected result: Database created, tables present, application running.
Cleanup: Drop the database.

## TC-013 - Existing database is not recreated
Outcome: OUT-8 | Type: Regression | Priority: High
Preconditions: Database from TC-011 exists with data (an Super User and tables). Note the Super User username.
Steps:
1. Start the application again with the same variables.
2. Check the tables and data in the database.
Expected result: No error such as "database already exists". Existing tables and data are still present (not wiped). Repeat once for PostgreSQL.

## TC-014 - No permission to create database
Outcome: OUT-9 | Type: Negative | Priority: High
Preconditions: A database user without create-database rights (`limited_user`); database `missing_db_doc4ai` does not exist.
Test data: `DB_NAME=missing_db_doc4ai`, `DB_USER=limited_user`. Run for MySQL and PostgreSQL.
Steps:
1. Start in prod.
Expected result: Application stops with `Cannot create database missing_db_doc4ai: check that DB_USER may create databases or create the database manually`. No Super User questions; password not shown.

## TC-015 - Unsafe database name rejected
Outcome: OUT-10 | Type: Negative | Priority: High
Test data (one run each): `DB_NAME` = `test-db`, `a;drop`, `x"y`, `x` + backtick + `y`, `a b`. Use a valid server and credentials.
Steps:
1. Start in prod with each URL.
Expected result: Application stops with `DB_NAME may contain only letters, digits and _`. Nothing is created on the server (check the database list). Boundary: name `Test_DB_1` is accepted.

## TC-016 - Create Super User when none exists
Outcome: OUT-11 | Type: Positive | Priority: High
Preconditions: Fresh empty database (no users); valid prod variables.
Test data: username `root_admin`, password `Str0ngPass!`.
Steps:
1. Start in prod.
2. At `Super User username:` type `root_admin`.
3. At `Super User password:` type the password (typed characters are not displayed).
4. After startup, open the login page and log in with these credentials.
Expected result: No "Reset" question is asked. Login succeeds as Super User. Password is not echoed or logged.

## TC-017 - Existing Super User: reset question is shown
Outcome: OUT-12 | Type: Positive | Priority: High
Preconditions: Super User `root_admin` exists (TC-016).
Steps:
1. Start in prod.
Expected result: Console shows `A Super User already exists. Reset its username and password? (yes/no):`. No username question is shown before an answer.

## TC-018 - Reset: yes
Outcome: OUT-13 | Type: Positive | Priority: High
Preconditions: As TC-017.
Test data: new username `new_admin`, new password `N3wPass!`.
Steps:
1. Start in prod; answer `yes` (also try `y` on a later run).
2. Enter `new_admin` and `N3wPass!` at the username/password questions.
3. Open the login page; log in with `new_admin` / `N3wPass!`.
4. Log out; try `root_admin` / `Str0ngPass!`.
Expected result: Step 3 succeeds. Step 4 fails (invalid credentials). Only one Super User exists.

## TC-019 - Reset: no
Outcome: OUT-14 | Type: Positive | Priority: High
Preconditions: Super User exists with known credentials.
Steps:
1. Start in prod; answer `no` (also try `n` on a later run).
2. Log in with the existing credentials.
Expected result: No username or password questions are asked. Login with the existing credentials works. Any other answer (e.g. `maybe`) repeats the reset question.

## TC-020 - Blank username and password re-asked
Outcome: OUT-15 | Type: Negative | Priority: High
Preconditions: No Super User (fresh database). Repeat in reset flow (TC-018).
Steps:
1. Start in prod.
2. At the username question press Enter with nothing (then type only spaces, Enter).
3. At the repeated question `Super User username (required):` type `admin1`.
4. At the password question press Enter with nothing.
5. At `Super User password (required):` type `Pass123!`.
Expected result: Each blank answer is rejected and the question repeats with "(required)". After valid input startup continues. The password never appears in the console or log file.

## TC-021 - No console, DB variable missing
Outcome: OUT-16 | Type: Negative | Priority: High
Preconditions: Run without a terminal, e.g. `java -jar ... --spring.profiles.active=prod < /dev/null` or as a background service.
Test data: Leave out one at a time: `DB_VENDOR`, `DB_URL`, `DB_NAME`, `DB_USER`, `DB_PWD`; others valid.
Steps:
1. Start in prod for each missing variable.
Expected result: Application stops with `Missing <NAME> and no console is available to ask for it; set the <NAME> environment variable`, naming the missing variable.

## TC-022 - No console, Super User question needed
Outcome: OUT-16 | Type: Negative | Priority: High
Preconditions: All four DB variables valid; no console (as TC-021). Run once with no Super User existing and once with one existing.
Steps:
1. Start in prod.
Expected result: Application stops with `Super User username and password are required but no console is available to ask for them; run the application from an interactive terminal`.

## TC-023 - Schema parity and app operations
Outcome: OUT-17 | Type: Positive | Priority: High
Preconditions: Two fresh databases, one MySQL, one PostgreSQL. Run the steps once per vendor.
Steps:
1. Start in prod against the database and create the Super User.
2. Compare the list of tables in both databases.
3. Log in as Super User.
4. Perform the main data actions of the application (create a user, create and edit a project/document, log out and in again) [verify against current screens].
5. Check the application log for database errors.
Expected result: Both databases have the same set of tables. Dates and times are saved and shown correctly. All actions succeed with no database errors in the log, on both vendors.

## TC-025 - Server address and database name give the connection
Outcome: OUT-19 | Type: Happy | Priority: High
Preconditions: MySQL or PostgreSQL reachable.
Test data: `DB_URL=localhost:3306` (also `jdbc:mysql://localhost:3306`), `DB_NAME=test_db_doc4ai`, valid credentials.
Steps:
1. Start in prod.
Expected result: Application connects to that server and uses database `test_db_doc4ai`.

## TC-026 - DB_NAME asked separately
Outcome: OUT-20 | Type: Happy | Priority: Medium
Preconditions: `DB_NAME` not set; other variables valid.
Steps:
1. Start in prod in a terminal; press Enter on the database name question, then type `test_db_doc4ai`.
Expected result: The question names `DB_NAME`; the blank answer is asked again; the typed name is used.

## TC-027 - Malformed DB_URL
Outcome: OUT-22 | Type: Negative | Priority: High
Test data: `DB_URL=localhost:3306/doc4ai`, `jdbc:mysql://localhost:3306/doc4ai`, `local host:3306`.
Steps:
1. Start in prod for each value.
Expected result: Application stops with a message naming `DB_URL`; nothing is created on the server.

## TC-024 - Automated tests still pass
Outcome: OUT-2, OUT-17, OUT-18 | Type: Regression | Priority: Medium
Steps:
1. Run `./mvnw test`.
Expected result: Build succeeds with all tests passing.

## Coverage
| Outcome | Test cases |
|---|---|
| OUT-1 | TC-001 |
| OUT-2 | TC-002, TC-024 |
| OUT-3 | TC-004, TC-005 |
| OUT-4 | TC-006 |
| OUT-5 | TC-007, TC-008 |
| OUT-6 | TC-009, TC-010 |
| OUT-7 | TC-011, TC-012 |
| OUT-8 | TC-013 |
| OUT-9 | TC-014 |
| OUT-10 | TC-015 |
| OUT-11 | TC-016 |
| OUT-12 | TC-017 |
| OUT-13 | TC-018 |
| OUT-14 | TC-019 |
| OUT-15 | TC-020 |
| OUT-16 | TC-021, TC-022 |
| OUT-17 | TC-023, TC-024 |
| OUT-18 | TC-003, TC-024 |
| OUT-19 | TC-025 |
| OUT-20 | TC-026 |
| OUT-21 | TC-021 |
| OUT-22 | TC-027 |

## TC-DEV-URL - Invalid dev database configuration
Outcome: OUT-24 | Type: Negative | Priority: Medium
Preconditions: None.
Test data: In `application-dev.yml` set `doc4ai.database.url` to `localhost:3306/doc4ai`.
Steps:
1. Start the application with the dev profile.
Expected result: Startup fails with a message naming `doc4ai.database.url`; the password is not shown. The same happens for a missing or unsupported `doc4ai.database.vendor` (message names that property).
Cleanup: Restore `application-dev.yml`.
