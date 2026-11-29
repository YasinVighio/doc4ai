# Implementer brief - Foundation
Goal: make all new tests (written from `.ai-work/foundation/outcomes.md`, OUT-1..30) and existing tests pass. Do not edit tests. Contracts: `.ai-work/foundation/junit-brief.md` section "Contracts" - match names/signatures exactly. Tests: `src/test/java/org/codekraken/doc4ai/**` (once written).
Detail sources: `docs/fsd.md` sections 5, 6, 18, 19, 20.2, 22; do not read the BRD.

## Outcome -> Then
1 default profile dev | 2 dev SU from application-dev.yml | 3 dev bootstrap idempotent | 4 prod prompts only missing vars | 5 prod DB failure aborts, no secrets | 6 prod SU always prompted/created | 7 prod SU password updated | 8 console fallback | 9 Liquibase on startup, no JPA ddl | 10 hashed passwords | 11 create user | 12 duplicate username (case-insens.) | 13 group + permissions | 14 permissions from groups | 15 SU bypass | 16 non-admin denied | 17 group delete moves members to "Default View Only" | 18 reject if fallback missing | 19 empty group deletable | 20/21 deactivate (sessions expired, no login) | 22 delete user | 23 SU protected | 24 admin password reset | 25 authentication | 26 autocomplete max 10 | 27 actuator SU-only | 28 audit | 29 audit read permission | 30 context loads.

## Project state
Skeleton only: `pom.xml` (Boot 4.2.0, Java 25, Lombok), `src/main/java/org/codekraken/doc4ai/Doc4aiApplication.java`, `src/main/resources/application.yaml`. Java at `~/.jdks/openjdk-25.0.2` (set JAVA_HOME). Verify Boot 4 starter/artifact names against the Boot 4.2.0 BOM (e.g. Liquibase/Flyway starters, test slices, `spring-boot-starter-security-test`) before use.

## Approved changes
- Add dependencies: data-jpa, security, web (webmvc), validation, actuator, liquibase-core, postgresql (runtime), h2 (test), spring security test. No other dependencies. No version changes.
- Liquibase: master changelog `src/main/resources/db/changelog/db.changelog-master.yaml` (+ per-change files), PostgreSQL/H2-portable; `spring.jpa.hibernate.ddl-auto=none`; runs on startup. Tables: `app_user` (incl. `password_hash`, `active`, `super_user`, unique case-insensitive username), `user_group`, `user_group_member`, `group_permission` (entity, action), `audit_log`. Do not seed permissions or the Default View Only group.
- Config: `application.yaml` sets `spring.profiles.default: dev`; `application-dev.yml` holds dev PostgreSQL + `doc4ai.superuser.*` (placeholder dev values, no real secrets); `application-test.yml` for H2 (PostgreSQL mode). Prod: DB settings resolved/validated before context starts (e.g. EnvironmentPostProcessor/SpringApplication launcher), console prompts via `System.out.println` + Scanner, `System.console().readPassword()` with Scanner fallback; wait indefinitely for input.
- Dedicated `@Configuration` logging class (FSD 20.1); never log passwords/tokens/DB credentials.
- Security: BCrypt hashing; form login + HTTP Basic for `/actuator/**`; Actuator health/metrics/threaddump/heapdump restricted to Super User, not exposed via any other path.
- Permission check: Super User always allowed; else union of permissions from user's groups. Admin operations check `ENTITY:ACTION` from the junit brief.
- Audit every mutation in contract; no secrets in details. Audit written in same transaction as the action.
- Decisions: deactivated user cannot log in, data/groups kept; SU cannot be deactivated/deleted; group delete with members and no `Default View Only` group -> `GroupHasMembersException` (tell deleter to move users first); empty group deletable.

## Constraints / out of scope
No UI/Thymeleaf, REST controllers, MCP, tokens, workspaces, documents, search, export, retention. Layering: controllers (none yet) -> services -> repositories; entities not exposed (use records). Transactions on services. Skills: java, spring-boot, spring-data-jpa, hibernate, postgresql, web-security.

## Also deliver
`docs/implementation-status.md`: short table of implemented vs remaining BRD/FSD areas (Foundation done; remaining: MCP tokens + revoke hooks on deactivate/delete, private resources, workspaces, doc groups, documents/versioning, workflow/review/change requests, search/pgvector, export, Thymeleaf User View/Admin Panel, date format settings, retention/cleanup job, user-delete private-resource cascade, open FSD decisions).
