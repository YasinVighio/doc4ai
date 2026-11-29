# Outcomes - Foundation (bootstrap, users, groups, permissions, auth, audit)
Sources: docs/brd.md, docs/fsd.md
Context: Java 25, Spring Boot 4.2.0 (pom.xml:8-10,22), package org.codekraken.doc4ai, empty skeleton (Doc4aiApplication.java, application.yaml). JDK at ~/.jdks/openjdk-25.0.2.
Developer decisions: slice = Foundation; Liquibase migrations run on startup; final implementation-status brief listing done/remaining.
Assumptions (A): see bottom.

| ID | Outcome | Given / When / Then | Source | Kind |
|----|---------|--------------------|--------|------|
| OUT-1 | Default env is dev | Given no profile supplied When app starts Then `dev` profile is active | BRD BR-20, FSD 22.1 | happy |
| OUT-2 | Dev Super User bootstrap | Given dev config has SU username/password When app starts Then SU exists with that username and can authenticate | FSD 22.2 | happy |
| OUT-3 | Dev bootstrap idempotent | Given SU already exists When app starts again Then no duplicate SU is created | FSD 22.2 (A1) | boundary |
| OUT-4 | Prod DB vars prompted | Given prod and POSTGRES_DB_URL/USER/PWD partly missing When bootstrap runs Then only missing values are requested from console input | FSD 22.3 | happy |
| OUT-5 | Prod DB failure aborts | Given prod and DB connection test fails When bootstrap runs Then clear actionable error shown, startup aborts, no further initialisation, no secret shown | FSD 22.3, 22.5 | negative |
| OUT-6 | Prod SU always prompted, created | Given prod, DB OK, SU absent When bootstrap runs Then SU username+password are always prompted and SU is created | FSD 22.4 | happy |
| OUT-7 | Prod SU password updated | Given prod and SU exists When bootstrap runs with new password Then SU password is replaced and new password authenticates | FSD 22.4 | happy |
| OUT-8 | Masked input fallback | Given no system console When password is prompted Then fallback reader is used and password is never echoed/logged | FSD 22.4, 22.5 | boundary |
| OUT-9 | Migrations on startup | Given empty database When app starts Then Liquibase applies changelogs and schema exists; JPA does not generate schema | developer | happy |
| OUT-10 | Passwords hashed | Given any user created/password changed When stored Then stored value is not plain text | FSD 18.2 | happy |
| OUT-11 | SU creates user | Given SU When creates user (name, username, password) Then user exists, active, audited | BRD 5.1 | happy |
| OUT-12 | Duplicate username refused | Given username exists (case-insensitive, A2) When creating same Then rejected, no new user | FSD 5 (A2) | negative |
| OUT-13 | Create group + permissions | Given SU When creates group and grants (entity, action) permissions Then group stores them; change audited | BR-03, FSD 6.2 | happy |
| OUT-14 | Permissions from groups | Given user in group with permission P When checked Then P allowed; permission not granted by any group is denied; user without group denied | BR-03, FSD 6.1 | happy/negative |
| OUT-15 | Super User all-powerful | Given SU When any permission checked Then allowed (A3) | FSD 3.1 | happy |
| OUT-16 | Non-SU cannot administer | Given regular user lacking admin permission When create user/group, change permission, update password Then access denied, nothing changed | BR-18, FSD 3.1 | permission |
| OUT-17 | Group delete reassigns | Given group with members and group "Default View Only" exists When group deleted Then members kept and moved to Default View Only; audited | BR rule 3, FSD 5.3 | happy |
| OUT-18 | Group delete w/o fallback | Given group has members and no Default View Only group When delete attempted Then rejected with clear error telling the deleter to move users to another group first; group and memberships unchanged (A4) | FSD 5.3 open | negative |
| OUT-19 | Empty group deletable | Given group without members When deleted Then removed even if fallback absent | FSD 5.3 | boundary |
| OUT-20 | Deactivate user | Given active user with sessions When SU deactivates Then sessions removed, user cannot log in, data/group membership kept, audited (A5) | BR-15, FSD 5.5 | happy |
| OUT-21 | Deactivated login denied | Given deactivated user When logs in with correct password Then authentication fails | FSD 5.5 (A5) | negative |
| OUT-22 | Delete user | Given user When SU deletes Then user and sessions removed, username reusable, audited | BR-15, FSD 5.6 | happy |
| OUT-23 | SU protected | Given SU account When deactivate or delete attempted Then rejected (A6) | A6 | negative |
| OUT-24 | SU resets any password | Given SU and any user When updates password Then new password authenticates, old fails, change audited without password value | BR-16, FSD 18.2 | happy |
| OUT-25 | Authentication | Given active user When correct credentials Then success; wrong password or unknown user Then failure with same generic error | FSD 5.1 | happy/negative |
| OUT-26 | User autocomplete | Given users When search text matches name or username (case-insensitive, partial) Then only matches returned, max 10; no match -> empty | BRD 9, FSD 5.4 | happy/boundary |
| OUT-27 | Actuator SU only | Given running app When anonymous or non-SU requests health/metrics/threaddump/heapdump Then 401/403; SU gets 200 (heapdump not downloaded in test) | BR-19, FSD 20.2 | permission |
| OUT-28 | Audit written | Given audited action (user create/update/deactivate/delete, group create/update/delete/membership, permission change, admin password update) When performed Then audit record with actor, action, target, time exists; no secrets in it | BR-18, FSD 19.1 | happy |
| OUT-29 | Audit read permission | Given audit records When user without audit-view permission reads Then denied; SU or permitted user sees them | FSD 18.4, 19.2 | permission |
| OUT-30 | Existing context loads | Given test profile When context starts Then application starts (existing contextLoads stays green) | regression | regression |

## Assumptions
- A1 SU identified by flag on user; at most one SU. Dev bootstrap leaves existing SU untouched (prod updates password, OUT-7).
- A2 Usernames unique, case-insensitive.
- A3 SU bypasses permission catalogue; permission catalogue = (entity, action) pairs stored as data, no seeded matrix (FSD 25.12 open). Foundation scopes: global only; Document Group boundary precedence deferred to document slice.
- A4 Open FSD 5.3 resolved as "reject".
- A5 Open FSD 5.5: deactivated user cannot log in; reactivation supported by flag only if trivial, otherwise deferred.
- A6 SU cannot be deactivated/deleted.
- A7 (developer decision) Prod with missing values and no console: wait for input (no fail-fast). OUT-8 fallback reader covers this.
- Developer decisions: A4 reject with message telling deleter to move users first; A5 deactivated = no login, data/groups kept; A3/A6 confirmed; dependencies approved. Outcomes approved by developer via Q&A.
- Deferred (remaining list): MCP tokens (deactivation/deletion token revocation hooks), private resources, workspaces, docs, workflow, search/pgvector, export, MCP tools, Thymeleaf UI/Admin Panel, date format, retention, cleanup job.
- Tests: H2 (PostgreSQL mode) + `test` profile; Liquibase changelogs must be H2/PostgreSQL-portable.
- New dependencies required (approval): data-jpa, security, web, validation, actuator, liquibase-core, postgresql, h2 (test), spring-security-test.
