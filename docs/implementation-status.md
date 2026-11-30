# Implementation status

| Area (BRD/FSD) | Status |
| --- | --- |
| Foundation: profiles (dev default, prod bootstrap), Liquibase schema, users, groups, permissions, Super User, authentication, sessions, audit log, Actuator (Super User only), logging configuration | Done |
| Package layout (`domain`, `dto`, `exception`, `util` per feature), Lombok | Done (applied to foundation and phase 2) |
| Scoped permissions (global / Workspace / Document Group, group boundary precedence) | Done |
| Workspaces (no delete), Document Groups (delete only when empty), Document Types | Done |
| Private documents and private groups, user-delete cascade of private resources | Done |
| Documents: create/view/update/delete/move, tags, versioning (direct vs staged updates) | Done |
| Workflow: direct/approval publishing, approve/reject, suggestions, rejection disposition choice | Done |
| Change requests (submit, pool, reassign, complete, unassigned after user delete) | Done |
| Sharing private documents/groups into Workspaces and Document Groups | Done |
| Audit entries for phase 2 actions | Done |
| MCP tokens and revoke hooks on user deactivate/delete | Done (service layer) |
| MCP server: Spring AI MCP starter (spring-ai-starter-mcp-server-webmvc 2.1.0, streamable HTTP at /mcp), bearer token, CSRF-exempt, stateless; 6 tools (create/fetch/update/search doc, fetch workspace, fetch doc group) over existing services via McpToolConfig | Done |
| Search: tag-based | Done (service layer) |
| Search: semantic (pgvector) | Remaining |
| Export (ZIP with metadata.json + content.md, content-only .md) | Done (service layer) |
| REST layer (/api/**, JSON errors 401/403/404/409/400), Thymeleaf User View and Admin Panel (vendored Bootstrap/jQuery/marked/DOMPurify/Mermaid, user autocomplete) | Done |
| Date format settings, rejected-document retention setting | Done (service layer) |
| Scheduled cleanup of rejected documents | Done |
| Dark GitHub-style theme (Bootstrap dark mode + `app.css`); verified by tests only, not visually in a browser | Done |
| Admin performance monitor (`/admin/monitor`, `/api/admin/monitor/*`, Super User only): threads, scheduled jobs (running/waiting), memory, heap dump download (audited as `HEAP_DUMP_DOWNLOADED`), database status. PostgreSQL statistics query is untested on a real PostgreSQL | Done |
| Notifications (service layer, Liquibase 004, REST, User View page) | Done |
| User reactivation, password reset, user autocomplete, date formatter (service layer) | Done |
| Audit immutability (append-only repository), non-interactive prod bootstrap fails fast | Done |
| Thymeleaf management screens: workspace/doc group create/edit/delete, document types, move/share, private groups, change request reassign/complete, rejection disposition, version history and view, tag search, navbar search and permission-aware links | Done |

Resolved follow-ups: private documents of other users are excluded in the `listAccessibleDocuments` query (permission checks remain in memory); scope mapping is shared via `DocumentScopes`. Notifications have REST (`/api/notifications`) and a User View page.

Known follow-ups: Liquibase changelogs not yet run against a real PostgreSQL.

Equality policy: entities extend `common.IdentifiedEntity` (equal when same type and same assigned id; unsaved entities equal only to themselves). Records (DTOs, `GroupPermission`) are equal by all fields. No copy constructors exist because nothing currently needs one; where one is added, the type should compare all fields.
