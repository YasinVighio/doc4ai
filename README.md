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
- **MCP server** (Streamable HTTP at `/mcp`, bearer-token auth, 13 tools)
- **Search**: tag-based (semantic search with pgvector is still planned)
- **Export**: ZIP (`metadata.json` + `content.md`) or content-only `.md`
- **Web UI** (Thymeleaf, dark theme) and Super User **Admin Panel**, plus a REST API under `/api/**`
- **Notifications**, audit log (append-only), performance monitor and Actuator (Super User only)
- Scheduled cleanup of rejected documents

See [`docs/implementation-status.md`](docs/implementation-status.md) for detailed status.

## Tech stack

Java 25 · Spring Boot 4.2.0 · Spring Security · Spring Data JPA · Liquibase · PostgreSQL · Thymeleaf · Spring AI MCP Server 2.1.0 · Lombok · Maven

## Getting started

### Prerequisites

- JDK 25
- PostgreSQL (the `dev` profile expects `localhost:5432/doc4ai`)

### Run (dev profile, default)

Dev defaults live in `src/main/resources/application-dev.yml` (placeholder values, development only):

| Setting | Default |
| --- | --- |
| Database URL | `jdbc:postgresql://localhost:5432/doc4ai` |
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
