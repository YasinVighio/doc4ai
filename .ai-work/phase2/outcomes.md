# Outcomes - Phase 2 (structure, workspaces, documents, workflow)
Builds on `.ai-work/foundation/outcomes.md`. Stack: Boot 4.2, Java 25, Lombok, Liquibase, H2 tests.
Rules: Lombok everywhere sensible; services take/return DTOs (entities never leave service layer); per feature sub-packages `domain`, `dto`, `exception`, `util` (e.g. `user.domain.AppUser`, `user.dto.UserSummary`).

| ID | Outcome | Kind |
|----|---------|------|
| P2-1 | Refactor: all foundation entities/DTOs/exceptions moved into `<feature>/domain|dto|exception|util` with Lombok; all 83 existing tests still pass (only imports changed) | regression |
| P2-2 | Scoped permissions: group grants (entity, action) at global, Workspace or Document Group scope; Doc Group grants override Workspace grants; none -> denied; Super User always allowed | happy/neg |
| P2-3 | Workspace create/view/update/list with publishing mode (DIRECT or APPROVAL); permission-checked; audited | happy/perm |
| P2-4 | No workspace delete operation exists | neg |
| P2-5 | Document Group create/view/update/list in workspace, own publishing mode overriding workspace; audited | happy |
| P2-6 | Doc Group delete refused while it holds documents (clear error); allowed when empty | neg/boundary |
| P2-7 | Document Types create/view/update/delete/list (permissioned); delete refused while in use | happy/neg |
| P2-8 | Private document create/view/update/delete by owner only; others can't see it | happy/perm |
| P2-9 | Private doc group create/update/delete with private documents inside; owner only | happy/perm |
| P2-10 | Create doc in DIRECT destination (needs DOCUMENT:CREATE in scope) -> PUBLISHED, version 1 | happy |
| P2-11 | Create doc in APPROVAL destination -> PENDING_REVIEW, no published version yet | happy |
| P2-12 | Create without permission -> denied; doc in a Doc Group uses the group's mode over workspace | perm/boundary |
| P2-13 | View needs DOCUMENT:VIEW in scope; otherwise denied and existence not disclosed (not-found) | perm |
| P2-14 | List documents returns only viewable ones (private own, workspace/group per permission) | perm |
| P2-15 | Tags normalised (trim, lowercase, no duplicates) and stored on the document | happy |
| P2-16 | Update pending doc updates it in place, no version | happy |
| P2-17 | Update published doc in DIRECT destination creates new version; old versions retained and listable | happy |
| P2-18 | Update published doc in APPROVAL destination by user without APPROVE permission creates staged update; published content and version unchanged until approved | happy |
| P2-19 | Same update by user with DOCUMENT:APPROVE permission creates new version directly | happy |
| P2-20 | Approve pending doc (DOCUMENT:APPROVE) -> PUBLISHED v1; approve staged update -> new version with staged content; approver and review recorded | happy |
| P2-21 | One approval suffices; a later decision on an already decided doc is refused | boundary |
| P2-22 | Reject pending doc (DOCUMENT:REJECT) -> REJECTED; any rejection rejects; reviewer recorded | happy |
| P2-23 | Published doc cannot be rejected; rejecting a staged update discards only the update | neg |
| P2-24 | Rejected doc cannot be updated/resubmitted | neg |
| P2-25 | On rejection author chooses KEEP_PRIVATE (doc becomes author's private doc) or DELETE_AFTER_RETENTION (stays REJECTED, flagged, rejectedAt set; cleanup job later phase) | happy |
| P2-26 | Approve/reject without permission denied | perm |
| P2-27 | Suggestion on pending doc (DOCUMENT:ADD_SUGGESTION): stored OPEN; applying it (needs UPDATE) changes content in place, no version, no new doc | happy |
| P2-28 | Delete document (DOCUMENT:DELETE separate from UPDATE); permanent incl. versions; published docs deletable by permitted users | happy/perm |
| P2-29 | Change request on published doc (DOCUMENT:SUBMIT_CHANGE_REQUEST) to a specific user: recipient must have UPDATE else refused; published content unchanged | happy/neg |
| P2-30 | Change request to Doc Group / Workspace scope: stays in pool for eligible (UPDATE) users; being recipient grants nothing | happy |
| P2-31 | Reassign change request (DOCUMENT:ASSIGN_CHANGE_REQUEST) to user with UPDATE; assignee without UPDATE refused | happy/neg |
| P2-32 | Complete a change request after the assignee updated the document | happy |
| P2-33 | Delete user: private docs and private groups (with docs) deleted; org docs remain, authorship name kept; pending approvals remain approvable | happy |
| P2-34 | Delete user who is a CR assignee -> CR becomes UNASSIGNED_CHANGE_REQUESTED (distinct from CHANGE_REQUESTED); reassignment fixes it | happy |
| P2-35 | Move document between workspace level and doc groups (needs UPDATE source, CREATE destination) | happy |
| P2-36 | Share private doc into workspace/doc group: needs DOCUMENT:CREATE in destination; follows destination mode (PENDING_REVIEW in APPROVAL mode); no bypass | happy/perm |
| P2-37 | Share private group into doc group: its docs join that group via destination workflow; into workspace: a Doc Group of the same name is created holding them (A) | happy |
| P2-38 | Audit records for all new mutations (workspace, group, type, document create/update/approve/reject/delete, CR submit/assign, share) without content/secrets | happy |

## Assumptions
- Doc Group boundary: if any of the user's groups has grants at the Doc Group scope, only those decide for docs in it; else Workspace-scope grants; else global grants.
- DOCUMENT:APPROVE holder directly publishes own updates to published docs (not creation, not sharing).
- CR "complete" is a manual action by the assignee/UPDATE holder. Group/workspace CRs have no assignee until reassigned.
- Private group shared into workspace -> new Doc Group (P2-37).
- Out of scope this phase: MCP, search/pgvector, export, Thymeleaf UI/Admin Panel, date format, retention job, notifications, REST controllers.
