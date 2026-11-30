# doc4ai

A multi-user Markdown/text knowledge management platform that serves governed, versioned, searchable organizational knowledge to AI agents through a [Model Context Protocol (MCP)](https://modelcontextprotocol.io) server.

Humans keep control over access, review, publication and change management; AI agents consume the authorized knowledge.

## Features

- **Organization**: Workspaces, Document Groups and Document Types
- **Documents**: create/update/move/delete, tags, version history
- **Workflow**: direct or approval-based publishing, approve/reject, suggestions, rejection disposition
- **Change requests**: submit, pool, reassign, complete
- **Private documents/groups** with sharing into Workspaces and Document Groups
- **Scoped permissions** (global / Workspace / Document Group)
- **MCP server** (Streamable HTTP at `/mcp`, bearer-token auth, 7 tools: create_doc, fetch_doc, update_doc, search_doc, fetch_workspace, fetch_doc_group, fetch_doc_type)
- **Search**: tag-based (semantic search with pgvector is still planned)
- **Export**: ZIP (`metadata.json` + `content.md`) or content-only `.md`
- **Web UI** (Thymeleaf, dark theme) and Super User **Admin Panel**, plus a REST API under `/api/**`
- **Notifications**, audit log (append-only), performance monitor and Actuator (Super User only)
- Scheduled cleanup of rejected documents

See [`docs/implementation-status.md`](docs/implementation-status.md) for detailed status.

## Tech stack

Java 25 · Spring Boot 4.2.0 · Spring Security · Spring Data JPA · Liquibase · PostgreSQL / MySQL · Thymeleaf · Spring AI MCP Server 2.1.0 · Lombok · Maven

## Getting started

### Prerequisites

- JDK 25
- PostgreSQL or MySQL (the `dev` profile expects PostgreSQL at `localhost:5432/doc4ai`; for MySQL set `doc4ai.database.vendor: mysql` and `doc4ai.database.url: localhost:3306` in `application-dev.yml`; the JDBC URL and driver are derived from `doc4ai.database.*`)
- Production (`prod` profile) reads `DB_VENDOR` (`postgres`/`mysql`, asked if missing), `DB_URL` (server `host:port` only, e.g. `localhost:5432`), `DB_NAME`, `DB_USER`, `DB_PWD` (each asked if missing); the database is created if absent

### Run (dev profile, default)

Dev defaults live in `src/main/resources/application-dev.yml` (placeholder values, development only):

| Setting | Default |
| --- | --- |
| Database vendor / server / name | `postgres` / `localhost:5432` / `doc4ai` (JDBC URL derived) |
| DB user / password | `postgres` / `pgadmin12` |
| Super User | `admin` / `admin` |

```bash
./mvnw spring-boot:run
```

The Liquibase schema is applied automatically on startup.

### Build a fat (executable) jar

```bash
./mvnw clean package -DskipTests
```

Spring Boot's Maven plugin repackages the application with all dependencies into `target/doc4ai-0.0.1-SNAPSHOT.jar`. Omit `-DskipTests` to run the tests as part of the build.

### Run (prod profile)

```bash
java -jar target/doc4ai-0.0.1-SNAPSHOT.jar --spring.profiles.active=prod
```

Or use the runner scripts: copy them next to the jar, edit `JAVA_HOME` and the `DB_*` variables at the top, and run them (they only set those variables and run `java -jar` with the `prod` profile; any variable you remove is asked on the console):

```bash
./doc4ai_runner.sh          # Linux/macOS
doc4ai_runner.bat           # Windows
```

The `prod` profile bootstraps the database settings and Super User at startup and fails fast if they cannot be resolved non-interactively.

### Test

```bash
./mvnw test
```

Tests use an in-memory H2 database.

## MCP

The server uses Spring AI's stateless Streamable HTTP transport at `/mcp`. Create an MCP token in the web UI (Tokens page) and send it as a bearer token:

```
Authorization: Bearer <token>
```

## Project layout

```
src/main/java/org/codekraken/doc4ai/
├── audit, bootstrap, config, common, security
├── user, group, privategroup, token
├── workspace, docgroup, doctype, document, changerequest
├── notification, settings, monitor
├── mcp      # MCP tool configuration and services
└── web      # REST controllers and Thymeleaf views
src/main/resources/   # templates, static assets, Liquibase changelogs
docs/                 # BRD, FSD, implementation status, test cases
```

## Documentation

- [Business Requirements (BRD)](docs/brd.md)
- [Functional Specification (FSD)](docs/fsd.md)
- [Database ERD (Mermaid)](docs/db-erd.mmd)
- [Implementation status](docs/implementation-status.md)
