# Outcomes - Phase 5 (missing UI screens)
Builds on phase 4 (`web/page` controllers, `templates/`, existing services; REST in `web/api`). Pages call existing services; no new business rules. Forms carry CSRF, output escaped, errors shown as a flash message (no stack trace), POST then redirect. Test style: `src/test/java/org/codekraken/doc4ai/web/UserPagesTests.java` + `WebTestSupport`. JAVA_HOME=~/.jdks/openjdk-25.0.2, `./mvnw`.

| ID | Outcome | Kind |
|----|---------|------|
| P5-1 | Workspace create (name, description, publishing mode) at `/workspaces/new`, link on home; POST `/workspaces`; permitted users only, others 403 | happy/perm |
| P5-2 | Workspace edit `/workspaces/{id}/edit` (POST same path) incl. publishing mode; denied without UPDATE | happy/perm |
| P5-3 | Doc group create `/workspaces/{id}/doc-groups/new` (POST `/workspaces/{id}/doc-groups`) and edit `/doc-groups/{id}/edit`, optional publishing mode override | happy |
| P5-4 | Doc group delete POST `/doc-groups/{id}/delete`; non-empty group shows the clear error, group stays | neg |
| P5-5 | `/document-types`: list, create (POST), edit (`/document-types/{id}` POST), delete (`/document-types/{id}/delete`); in-use delete shows error | happy/neg |
| P5-6 | Document move form, POST `/documents/{id}/move` (destinationType, destinationId); document ends up there | happy |
| P5-7 | Private document share POST `/documents/{id}/share`; follows destination workflow (pending in approval mode); denied shows error | happy/perm |
| P5-8 | `/private`: create group (POST `/private-groups`), rename, delete, share into workspace/doc group (`/private-groups/{id}/share`) | happy |
| P5-9 | Change requests on document page with Reassign (POST `/documents/{id}/change-requests/{crId}/reassign`) and Complete (`.../complete`); permissions enforced | happy/perm |
| P5-10 | Rejected document page: author chooses Keep private / Delete after retention (POST `/documents/{id}/disposition`) | happy |
| P5-11 | Document page shows version history, view of old version `/documents/{id}/versions/{n}` | happy |
| P5-12 | `/search?tags=a,b` lists only accessible docs; search box in navbar | happy/perm |
| P5-13 | Export links (Markdown, ZIP) on document page pointing to `/api/documents/{id}/export?format=` | happy |
| P5-14 | New pages format dates via DateFormatter; navbar links to new screens only shown when permitted, still enforced server-side | regression |
