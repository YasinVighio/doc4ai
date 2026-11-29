# Test Cases - Phase 2 (structure, workspaces, documents, workflow)
Outcomes covered: P2-1..P2-38

Note: Phase 2 has no screen and no REST API. Everything is service-level, so only startup, database tables, and the existing login/actuator checks can be done by hand (TC-001..TC-004). All other outcomes are checked by the automated suite (TC-005 maps each outcome to its test class).

Common setup: same as `foundation.md` (dev profile, PostgreSQL `doc4ai` at `localhost:5432`, user `doc4ai`, password `doc4ai-dev`, Super User `admin` / `ChangeMe-Dev-1`, app at `http://localhost:8080`, "DB tool" = psql or similar).

## TC-001 - Migration 002 applies on PostgreSQL
Outcome: P2-2, P2-3, P2-5, P2-7, P2-9, P2-10, P2-15, P2-17, P2-20, P2-22, P2-27, P2-29 (data storage) | Type: Positive | Priority: High
Preconditions: Database from the foundation phase (or an empty one).
Steps:
1. Start the app (`./mvnw spring-boot:run`).
2. Read the startup log.
3. In the DB tool, list the tables.
4. In the DB tool, list the rows of `databasechangelog`.
Expected result: Startup has no errors. Tables exist: `group_permission`, `workspace`, `doc_group`, `document_type`, `private_group`, `document`, `document_tag`, `document_version`, `document_review`, `suggestion`, `change_request`. `databasechangelog` has an entry for the file `002-documents.yaml`.

## TC-002 - Restart does not re-apply migration
Outcome: P2-1 | Type: Boundary | Priority: Medium
Preconditions: TC-001 done.
Steps:
1. Stop the app.
2. Start it again.
3. Count rows in `databasechangelog` for `002-documents.yaml`.
Expected result: Starts without errors. The row count is the same as in TC-001.

## TC-003 - Existing login still works after refactor
Outcome: P2-1 | Type: Positive (regression) | Priority: High
Preconditions: App running.
Steps:
1. Open `http://localhost:8080/login`.
2. Enter `admin` / `ChangeMe-Dev-1`, click "Sign in".
3. Repeat with a wrong password.
Expected result: Step 2: login succeeds, no "Bad credentials". Step 3: login is refused and the login page shows an error.

## TC-004 - Actuator protection still works
Outcome: P2-1 | Type: Permission (regression) | Priority: Medium
Preconditions: App running.
Steps:
1. Run `curl -i http://localhost:8080/actuator/health`.
2. Run `curl -i -u admin:ChangeMe-Dev-1 http://localhost:8080/actuator/health`.
3. Run `curl -i -u admin:wrong http://localhost:8080/actuator/health`.
Expected result: Step 1: 401. Step 2: 200 with `"status":"UP"`. Step 3: 401.

## TC-005 - Run the automated suite
Outcome: P2-1..P2-38 | Type: Regression | Priority: High
Preconditions: Java 25. No running app or database needed (tests use H2).
Steps:
1. Run `./mvnw test` in the project folder.
2. Read the final summary.
3. Check that the test classes in the table below ran.
Expected result: `BUILD SUCCESS`, 0 failures, 0 errors. The old 83 foundation tests are still included and pass (P2-1). Each class below ran:

| Outcome | Test class |
|---|---|
| P2-1 | all foundation tests (Doc4aiApplicationTests, ConfigurationTests, UserServiceTests, UserGroupServiceTests, PermissionServiceTests, bootstrap tests, ActuatorSecurityTests, SessionRemovalTests) |
| P2-2, P2-26 (permission part) | ScopedPermissionTests |
| P2-3, P2-4 | WorkspaceServiceTests |
| P2-5, P2-6 | DocGroupServiceTests |
| P2-7 | DocumentTypeServiceTests |
| P2-8, P2-9 | PrivateDocumentTests |
| P2-10..P2-15 | DocumentCreationTests |
| P2-16..P2-19 | DocumentUpdateTests |
| P2-20..P2-26 | DocumentReviewTests |
| P2-27 | SuggestionServiceTests |
| P2-28, P2-35 | DocumentDeleteAndMoveTests |
| P2-29..P2-32, P2-34 | ChangeRequestServiceTests |
| P2-33, P2-34 | UserDeletionWithDocumentsTests |
| P2-36, P2-37 | SharingServiceTests |
| P2-38 | Phase2AuditTests |

Cleanup: none.

## TC-006 - Source layout check
Outcome: P2-1 | Type: Positive | Priority: Low
Preconditions: Project source available.
Steps:
1. Open `src/main/java/org/codekraken/doc4ai/user`.
2. Look at its sub-folders.
3. Repeat for `group`, `workspace`, `docgroup`, `document`.
Expected result: Each feature folder holds sub-folders such as `domain`, `dto`, `exception` (and `util` where needed) instead of loose classes. For example `user/domain` contains the user entity and `user/dto` contains the user summary.

## TC-007 - Workspace cannot be deleted (no delete operation)
Outcome: P2-4 | Type: Negative | Priority: Low
Preconditions: Project source available.
Steps:
1. Open the workspace service file in `src/main/java/org/codekraken/doc4ai/workspace`.
2. Look through its public operations.
Expected result: Operations exist for create, view, update, list only. No delete operation is present. (Also checked by WorkspaceServiceTests in TC-005.)

## Coverage
| Outcome | Test cases |
|---|---|
| P2-1 | TC-002, TC-003, TC-004, TC-005, TC-006 |
| P2-2..P2-3, P2-5..P2-38 | TC-005 (automated); storage for tables also TC-001 |
| P2-4 | TC-005, TC-007 |
