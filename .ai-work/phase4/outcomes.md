# Outcomes - Phase 4 (MCP server, notifications, REST, UI, decisions)
Builds on phases 1-3. Boot 4.2, Java 25, H2 tests. Services take actor username and return DTOs.
Decisions: Spring AI MCP server starter; semantic search left out; REST + Thymeleaf (User View + Admin Panel, Bootstrap, jQuery); in-app notifications; deactivated users cannot log in and Super User can reactivate (private docs kept, hidden from others); audit immutable and never purged (no update/delete API); prod without console and missing values fails fast with clear message.

## 4a - Backend
| ID | Outcome | Kind |
|----|---------|------|
| P4-1 | MCP endpoint authenticates `Authorization: Bearer <token>` via McpTokenService.validate; missing/invalid/expired token -> 401, no tool runs | perm |
| P4-2 | Tools exist exactly: create_doc, fetch_doc, update_doc, list_doc, search_doc, create_workspace, fetch_workspace, update_workspace, list_workspace, create_doc_group, fetch_doc_group, update_doc_group, list_doc_group; no workspace/doc-group delete tool | regression |
| P4-3 | Every tool runs as the token's user and uses the same services/permissions as User View; denied -> error without disclosing existence | perm |
| P4-4 | fetch_doc returns content, metadata, status, version, reviews, suggestions, change requests; not viewable -> not found | happy/perm |
| P4-5 | search_doc does tag search over accessible docs only (semantic mode not supported: clear message) | happy |
| P4-6 | Tokens/secrets never appear in logs or error messages | perm |
| P4-7 | In-app notification created for: pending doc to approvers, approval, rejection (to author), change request submitted/reassigned (to recipients/assignee), rejected cleanup (to author) | happy |
| P4-8 | User lists own notifications, marks read, sees unread count; cannot see others' | perm |
| P4-9 | Deactivated user cannot log in; Super User reactivates and login works again; tokens stay deleted | happy/neg |
| P4-10 | Deactivated user's private docs/groups are not visible to others and are kept | perm |
| P4-11 | Audit records can't be updated or deleted through any service/repository API | regression |
| P4-12 | Prod bootstrap with missing DB/Super User values and no console fails with clear message (no hang) | neg |
| P4-13 | User autocomplete: name/username match, max 10, only matches | happy/boundary |
| P4-14 | Super User resets any user's password (hashed, not logged, not audited with value); others refused | happy/perm |
| P4-15 | Date format setting is applied by a DateFormatter service used for display in UI/REST | happy |

## 4b - Web
| ID | Outcome | Kind |
|----|---------|------|
| P4-20 | REST under /api (JSON, session auth, CSRF for browser): workspaces, doc groups, document types, documents (CRUD, move, approve, reject, disposition, versions, reviews, suggestions, change requests, share), private groups, tokens (create returns secret once), notifications, search by tags, export (.md and .zip), user autocomplete | happy |
| P4-21 | REST maps errors: 401 unauthenticated, 403 forbidden, 404 not found/hidden, 400/422 validation, 409 conflict; no stack traces | neg |
| P4-22 | REST enforces same permissions as services (view/update denied cases) | perm |
| P4-23 | Admin REST + pages (Super User only): users, groups, permissions, settings (date format, retention, cleanup), password reset, audit view, deactivate/reactivate | perm |
| P4-24 | Thymeleaf User View pages: login, workspace/group/document browse, document view/edit, private docs, tokens, notifications; Markdown preview with Mermaid rendering; original source preserved | happy |
| P4-25 | Thymeleaf Admin Panel pages under /admin (Super User only) | perm |
| P4-26 | Pages: output escaped, CSRF on forms, user autocomplete widget (max 10, refresh on input) | perm |
| P4-27 | Actuator still Super User only; login/logout work | regression |

Out of scope: semantic search/pgvector.
