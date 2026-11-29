# Implementer brief - Phase 2
Make all P2 tests (from `.ai-work/phase2/outcomes.md`, Then-statements are the outcome table) and all existing tests pass; do not edit tests. Contracts: `.ai-work/phase2/junit-brief.md` section "Permission vocabulary" and "Contracts" - match exactly. FSD detail: `docs/fsd.md` sections 6, 7, 8, 9, 10, 11, 12, 13. Foundation brief: `.ai-work/foundation/implementer-brief.md` still applies (security, audit in same transaction, Liquibase).
Env: JAVA_HOME=~/.jdks/openjdk-25.0.2; `./mvnw -q --no-transfer-progress test`.

## Developer rules (mandatory)
1. Lombok wherever it removes boilerplate (@Getter/@Setter/@RequiredArgsConstructor/@Slf4j/@Builder/@NoArgsConstructor); entities: no @Data.
2. DTOs for all service inputs/outputs; entities never leave the service layer; map in a mapper/util.
3. Per-feature packages with `domain` (entities, enums), `dto`, `exception`, `util` sub-packages; services/repositories in feature root. New features: `workspace`, `docgroup`, `doctype`, `privategroup`, `document`, `changerequest` (+ `security` additions). Follow the layout produced by the refactor (look at `user/`, `group/`).

## Design rules
- Liquibase: new changelog file `db/changelog/changes/002-documents.yaml` included in master; never edit 001. Tables for workspace, doc_group, document_type, private_group, document, document_version, document_tag, document_review, suggestion, change_request; `group_permission` gains scope_type/scope_id (default GLOBAL, existing rows stay valid; migration must be H2/PostgreSQL portable). `ddl-auto: none`.
- Scoped permission resolution (A): doc-group grants if any exist for the user's groups, else workspace grants, else global; Super User always allowed.
- Permission mapping: see junit brief "Permission vocabulary". Author may always view/update own PENDING_REVIEW/REJECTED document.
- Document states: PRIVATE; org: PENDING_REVIEW, PUBLISHED, REJECTED. Effective publishing mode = doc group's if set else workspace's.
- Create in DIRECT -> PUBLISHED + version 1; APPROVAL -> PENDING_REVIEW (no version). Approve -> PUBLISHED, v1 (or applies staged update as next version). Reject only PENDING_REVIEW docs (published doc -> InvalidDocumentStateException); rejecting a staged update discards the staged content only. Single decision: after decided, further approve/reject -> InvalidDocumentStateException. Reviews are recorded (ReviewDto).
- Update: PENDING_REVIEW in place, no version. PUBLISHED + DIRECT -> new version. PUBLISHED + APPROVAL -> staged update, unless actor has DOCUMENT:APPROVE in scope -> new version directly. REJECTED -> InvalidDocumentStateException. Private -> owner only, in place.
- Viewing non-visible doc: DocumentNotFoundException (no existence leak). List filters by View permission; private docs/groups owner-only.
- Tags: trim, lowercase, dedupe, drop blanks.
- Rejected + KEEP_PRIVATE: becomes PRIVATE doc owned by author. DELETE_AFTER_RETENTION: stays REJECTED, `rejectedAt` set at rejection time (cleanup job is a later phase).
- Doc group delete: only if no documents (DocGroupNotEmptyException). No workspace delete anywhere. Doc type delete refused if documents use it.
- Sharing: needs DOCUMENT:CREATE in destination, follows destination mode (no bypass, even for APPROVE holders). Private group -> DOC_GROUP: docs join it via same workflow; -> WORKSPACE: create DocGroup of same name (inherit mode), docs placed there via workflow; private group removed after sharing.
- Suggestions: only on PENDING_REVIEW docs; apply needs UPDATE and replaces content in place (no version).
- Change requests: see junit brief. Recipient (USER type) needs DOCUMENT:UPDATE in document scope else InvalidRecipientException. Published content never changes by CR. Reassign needs ASSIGN_CHANGE_REQUEST and assignee with UPDATE.
- `UserService.deleteUser` (foundation) extended: delete user's private docs and private groups; org docs stay (keep author username/name snapshot); pending docs stay approvable; CRs assigned to the user -> UNASSIGNED_CHANGE_REQUESTED, assignee null.
- Add audit entries (names in junit brief) in the same transaction; no document content in details.
- Update `docs/implementation-status.md` at the end (done vs remaining: MCP tokens/tools, search/pgvector, export, Thymeleaf UI/Admin Panel, date format, retention job, notifications, REST layer, open FSD items).

## Out of scope
MCP, search/pgvector, export, UI, REST controllers, retention cleanup job, notifications. No new dependencies unless unavoidable (ask via NEEDS_CLARIFICATION).
