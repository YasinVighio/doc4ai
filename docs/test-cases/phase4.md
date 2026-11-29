# Test Cases - Phase 4 (MCP server, notifications, REST, User View, Admin Panel)
Outcomes covered: P4-1..P4-27

## Common setup
- Start: `./mvnw spring-boot:run` (dev profile). Database values and the Super User are in `src/main/resources/application-dev.yml` (Super User `admin` / `ChangeMe-Dev-1`). App address: `http://localhost:8080`.
- Prod start: add `-Dspring-boot.run.profiles=prod`.
- "API client" = curl or Postman. For REST calls log in first and keep the session cookie. Browser-style POST/PUT/DELETE calls also need the CSRF token (the page header carries it); a call without it is refused.
- Create these users once with the Admin Panel (TC-020): `alice` (password `Alice-Pass-1`), `bob` (`Bob-Pass-1`), `carol` (`Carol-Pass-1`). Only `admin` is Super User.
- Workspaces, doc groups and document types have no create screen. Create them through the API (as `admin`):
  - `POST /api/workspaces` body `{"name":"WS-Approval","description":"test","publishingMode":"APPROVAL"}` (modes: `DIRECT`, `APPROVAL`). Also create `WS-Direct` with `DIRECT`.
  - `POST /api/document-types` body `{"name":"Guide"}` [verify body fields].
  - Give `alice` and `bob` the permissions they need (view/create/update; `bob` also approve) in Admin Panel > Groups and permissions [verify exact steps].
- Note the ids returned (called WS_ID, TYPE_ID below).
- MCP calls: `POST http://localhost:8080/mcp`, headers `Content-Type: application/json` and `Authorization: Bearer <secret>`. A token secret is made in TC-012.
- Log file = the console output of the running app.

---

## A. MCP server

## TC-001 - MCP rejects missing, wrong and expired tokens
Outcome: P4-1 | Type: Permission | Priority: High
Preconditions: App running. Token `T-ok` exists (TC-012). One token `T-exp` expired (create with 1 day, then ask a developer to move its expiry date, or skip this sub-step and note it).
Steps:
1. Send `POST /mcp` with body `{"jsonrpc":"2.0","id":1,"method":"tools/list"}` and no Authorization header.
2. Repeat with `Authorization: Bearer not-a-real-token`.
3. Repeat with `Authorization: Basic abc`.
4. Repeat with the expired token.
5. Repeat with `T-ok`.
Expected result: Steps 1-4: HTTP 401, no tool list in the body. Step 5: HTTP 200 with a list of tools.

## TC-002 - Tool list is exactly the 13 allowed tools
Outcome: P4-2 | Type: Regression | Priority: High
Preconditions: `T-ok` available.
Steps:
1. Send `tools/list` with `T-ok`.
2. Write down every tool name.
Expected result: Exactly: create_doc, fetch_doc, update_doc, list_doc, search_doc, create_workspace, fetch_workspace, update_workspace, list_workspace, create_doc_group, fetch_doc_group, update_doc_group, list_doc_group. No tool whose name contains "delete".
4. Send `tools/call` with `"name":"delete_workspace"` and empty arguments.
Expected (step 4): the answer is an error with text "Unknown tool"; nothing is deleted.

## TC-003 - Tools run as the token's user (create, list, update)
Outcome: P4-3 | Type: Positive | Priority: High
Preconditions: `alice` has a token `T-alice` and may create documents in `WS-Direct`.
Steps:
1. With `T-alice` call `create_doc` with arguments `{"title":"MCP Doc","documentTypeId":TYPE_ID,"content":"# Hello","tags":["mcp","phase4"],"destinationType":"WORKSPACE","destinationId":WS_DIRECT_ID}`.
2. Call `list_workspace`.
3. Call `fetch_workspace` with the id of `WS-Direct`.
4. Call `create_doc_group` with `{"workspaceId":WS_DIRECT_ID,"name":"MCP Group"}` and then `list_doc_group` with `{"workspaceId":WS_DIRECT_ID}`.
5. Open `http://localhost:8080/` as `alice` in a browser and open the workspace.
Expected result: Calls return `"isError":false` with the new data. The document author shown in the browser (document page, "by ...") is `alice`. `MCP Doc` appears in the workspace page.

## TC-004 - Tool denied without revealing existence
Outcome: P4-3 | Type: Permission | Priority: High
Preconditions: `alice` has a private document (id PRIV_ID). `bob` has token `T-bob` and no access to it. Also use an id that does not exist (999999).
Steps:
1. With `T-bob` call `fetch_doc` with `{"id":PRIV_ID}`.
2. With `T-bob` call `fetch_doc` with `{"id":999999}`.
3. With `T-bob` call `update_doc` for `PRIV_ID` (title, documentTypeId given).
4. With a user who has no update permission on a workspace, call `update_workspace`.
Expected result: Steps 1 and 2 give the same kind of answer (`"isError":true`, text "Document not found"). Steps 3 and 4 give `"isError":true` with text such as "Access denied" or "Document not found". Nothing changes. No answer says the document exists.

## TC-005 - fetch_doc returns the full document
Outcome: P4-4 | Type: Positive | Priority: High
Preconditions: A document with at least one version change, one review, one suggestion and one change request (create them in the browser, TC-024/TC-025). Token of a user who can view it.
Steps:
1. Call `fetch_doc` with the document id.
Expected result: The result text contains content, tags/metadata, status, version number, reviews, suggestions and change requests.

## TC-006 - search_doc by tags only sees accessible documents
Outcome: P4-5 | Type: Positive | Priority: High
Preconditions: `alice` created `MCP Doc` with tags `mcp`, `phase4` in a workspace `bob` can view. `alice` also has a private document tagged `mcp`.
Steps:
1. With `T-bob` call `search_doc` with `{"tags":["mcp"]}`.
2. With `T-alice` call `search_doc` with `{"tags":["mcp"]}`.
3. With `T-bob` call `search_doc` with `{"tags":["mcp"],"mode":"semantic"}`.
Expected result: Step 1: `MCP Doc` only, not the private one. Step 2: both documents. Step 3: `"isError":true` with a clear message: "Search mode 'semantic' is not supported; semantic search is not supported, search by tags instead".

## TC-007 - Bad tool arguments give a clear error
Outcome: P4-3 | Type: Negative | Priority: Low
Preconditions: `T-ok` available.
Steps:
1. Call `fetch_doc` with `{"id":"abc"}`.
2. Call `create_doc` with `{}`.
Expected result: `"isError":true`; message such as "Argument 'id' must be a number"; no stack trace.

## TC-008 - Tokens and secrets never in logs or errors
Outcome: P4-6 | Type: Permission | Priority: High
Preconditions: Run TC-001 first (the app log now contains those requests).
Steps:
1. Search the app log for the secret of `T-ok` and for the text `not-a-real-token`.
2. Search the log for `Alice-Pass-1` and for the new password used in TC-021.
3. Look at the body of each 401 or error answer from TC-001/TC-007.
Expected result: None of those values is found in the log or in any error body.

## B. Notifications

## TC-009 - Notification when a document needs review
Outcome: P4-7 | Type: Positive | Priority: High
Preconditions: `WS-Approval` exists. `alice` can create documents there; `bob` can approve there.
Steps:
1. Log in as `alice`. Click "New document". Fill Title `Needs Review`, choose Type, Destination `WS-Approval`, click "Create".
2. Log out. Log in as `bob`.
3. Look at the "Notifications" link in the top bar.
4. Click "Notifications".
Expected result: Step 3: red badge with count 1 (or more). Step 4: the line `Document "Needs Review" is waiting for review` with an "open" link and a "Mark read" button. `alice` herself gets no such notice.

## TC-010 - Notification on approval and on rejection
Outcome: P4-7 | Type: Positive | Priority: High
Preconditions: TC-009 done; also a second pending document `Needs Review 2` by `alice`.
Steps:
1. As `bob`, open `Needs Review`. Click "Approve".
2. As `bob`, open `Needs Review 2`. Click "Reject".
3. Log in as `alice`. Click "Notifications".
Expected result: Two lines: `Document "Needs Review" was approved` and `Document "Needs Review 2" was rejected`, both with the "open" link.

## TC-011 - Notification for change requests and cleanup of rejected document
Outcome: P4-7 | Type: Positive | Priority: Medium
Preconditions: Published document `Guide A` by `alice`. Users `bob` and `carol` exist. For cleanup: Admin Panel > Settings has "Delete rejected documents automatically" ticked and "Rejected document retention (days)" = 0 [verify that 0 triggers cleanup on the next run; otherwise ask a developer to age the rejected document].
Steps:
1. As `carol`, open `Guide A`. In "Change requests", type a text in "What should change?" and pick `bob` in the user field. Click "Submit change request" [verify the recipient type control].
2. Log in as `bob`. Open "Notifications".
3. As `alice` or `bob`, reassign the change request to `carol` (use the reassign control, or `POST /api/change-requests/{id}/reassign` [verify body]).
4. Log in as `carol`. Open "Notifications".
5. Make sure a rejected document of `alice` is past retention; wait for the clean-up run. Log in as `alice` and open "Notifications".
Expected result: Step 2: `A change was requested for document "Guide A"`. Step 4: `A change request for document "Guide A" was assigned to you`. Step 5: `Your rejected document "<title>" was deleted after the retention period` (no "open" link).

## C. Tokens (needed by section A)

## TC-012 - Create a token: secret shown once
Outcome: P4-20, P4-24 | Type: Positive | Priority: High
Preconditions: Logged in as `alice`.
Steps:
1. Click "Tokens". Page "MCP tokens" shows "You have no tokens.".
2. In "Create a token", type `T-alice` in "Name"; leave "Expires in days (optional)" empty. Click "Create".
3. Copy the secret from the yellow box ("Copy the secret now; it is shown only once").
4. Reload the page (open "Tokens" again).
5. Click "Revoke" next to a second token (create `T-tmp` first), then use `T-tmp` on `/mcp`.
Expected result: Step 2: box with the secret. Step 4: the token is in the table with Expires "Never", the secret is not shown again. Step 5: the token disappears; `/mcp` answers 401.

## D. Users: deactivate, reactivate, passwords, visibility

## TC-013 - Deactivated user cannot log in; reactivation restores login
Outcome: P4-9 | Type: Positive/Negative | Priority: High
Preconditions: `bob` has a token `T-bob`. Logged in as `admin`.
Steps:
1. Click "Admin" > "Users". Click "Deactivate" on the `bob` row.
2. Check the Status column for `bob`.
3. In a private window log in as `bob` / `Bob-Pass-1`.
4. Send `/mcp` `tools/list` with `T-bob`.
5. As `admin`, click "Reactivate" on `bob`.
6. Log in as `bob` again.
7. Open "Tokens" as `bob`. Send `/mcp` with `T-bob` again.
Expected result: Step 2: "Deactivated". Step 3: "Invalid username or password." Step 4: 401. Step 5: Status "Active". Step 6: login works. Step 7: the token list is empty ("You have no tokens.") and `T-bob` still gives 401; a new token must be created.

## TC-014 - Super User cannot be deactivated from the page
Outcome: P4-9, P4-23 | Type: Negative | Priority: Low
Preconditions: Logged in as `admin`.
Steps:
1. Open "Admin" > "Users". Look at the `admin` row.
2. Send `POST /api/admin/users/{adminId}/deactivate` with the session.
Expected result: Step 1: no Deactivate/Reactivate button on the `admin` row. Step 2: error 409, admin still active.

## TC-015 - Deactivated user's private documents are hidden but kept
Outcome: P4-10 | Type: Permission | Priority: High
Preconditions: `bob` has a private document `Bob Secret` and a private group shared with `alice` (document shared to that group).
Steps:
1. As `alice`, open `Bob Secret` through its shared link; note it works. (Skip if not shared.)
2. As `admin`, deactivate `bob`.
3. As `alice` and as `admin`, try to open `Bob Secret` (`/documents/{id}`) and search by its tag.
4. As `admin`, reactivate `bob`. Log in as `bob`, click "Private".
Expected result: Step 3: not found page / 404 for others, not in search. Step 4: `Bob Secret` and the private group are still there under "My private documents" and "Private groups".

## TC-016 - Super User resets a password
Outcome: P4-14 | Type: Positive | Priority: High
Preconditions: Logged in as `admin`. `carol` exists.
Steps:
1. "Admin" > "Users". In the `carol` row type `Carol-New-2` in "New password". Click "Reset".
2. Log out. Log in as `carol` with `Carol-Pass-1`.
3. Log in as `carol` with `Carol-New-2`.
4. Log in as `admin`. Open "Admin" > "Audit log". Find the password-reset entry.
5. Search the app log for `Carol-New-2`.
Expected result: Step 2: "Invalid username or password." Step 3: login works. Step 4: an entry exists for the reset, its Details do not contain the password. Step 5: not found.

## TC-017 - Others cannot reset passwords
Outcome: P4-14, P4-23 | Type: Permission | Priority: High
Preconditions: Logged in as `alice` (not Super User).
Steps:
1. Send `POST /api/admin/users/{carolId}/password` body `{"password":"Hacked-3"}`.
2. Open `http://localhost:8080/admin`.
3. Look at the top bar.
Expected result: Step 1: 403 and the password is unchanged (carol still logs in with her password). Step 2: access refused (403 page). Step 3: no "Admin" link.

## TC-018 - Create user from Admin Panel; duplicate refused
Outcome: P4-23 | Type: Positive/Negative | Priority: Medium
Preconditions: Logged in as `admin`.
Steps:
1. "Admin" > "Users". Under "Create a user" fill Name `Dave`, Username `dave`, Password `Dave-Pass-1`. Click "Create".
2. Repeat with the same username `dave`.
Expected result: Step 1: `dave` appears in the table as "Active". Step 2: refused (error, no second `dave`).

## E. Autocomplete

## TC-019 - User autocomplete: matches only, max 10
Outcome: P4-13, P4-26 | Type: Positive/Boundary | Priority: Medium
Preconditions: At least 12 users whose name or username contains `test` (e.g. test01..test12) plus `alice`.
Steps:
1. Open any document page as `alice`. Click the user search box (the field "Find a user (for recipient type USER)").
2. Type `ali`.
3. Clear it and type `test`.
4. Type `zzzz`.
5. In the API client call `GET /api/users/search?q=test`.
Expected result: Step 2: a list with `alice` ("Alice (alice)" style) and only matching users. Step 3: exactly 10 entries. Step 4: empty list. List refreshes while typing (a short pause after each key). Step 5: JSON array of at most 10 items.

## F. Admin Panel

## TC-020 - Admin Panel pages open for Super User
Outcome: P4-23, P4-25 | Type: Positive | Priority: High
Preconditions: Logged in as `admin`.
Steps:
1. Click "Admin" in the top bar.
2. Click each entry: "Users", "Groups and permissions", "Settings", "Audit log".
3. In "Groups and permissions" create a group, add a member, add a permission, then remove them [verify screen labels].
Expected result: Page "Admin Panel" lists the four entries; each page opens without error. Step 3 works and each change shows on the page.

## TC-021 - Admin pages and admin REST are closed to others and anonymous
Outcome: P4-23, P4-25 | Type: Permission | Priority: High
Preconditions: Logged out; then logged in as `alice`.
Steps:
1. Logged out: open `/admin`, `/admin/users`, `/admin/settings`, `/admin/audit`.
2. Logged out: `GET /api/admin/users` with the API client (no cookie).
3. As `alice`: open the same four pages.
4. As `alice`: `GET /api/admin/users`, `GET /api/admin/settings`, `GET /api/admin/audit`, `POST /api/admin/users/{id}/deactivate`.
Expected result: Step 1: redirected to "Log in". Step 2: 401 with JSON `{"status":401,"error":"Unauthorized","message":...}`. Steps 3-4: refused with 403; no data returned; nothing changed.

## TC-022 - Settings: date format, retention, cleanup
Outcome: P4-15, P4-23 | Type: Positive/Negative/Boundary | Priority: High
Preconditions: Logged in as `admin`. A document and a token exist.
Steps:
1. "Admin" > "Settings". Check the default values: "Date format" `yyyy-MM-dd HH:mm`, "Rejected document retention (days)" `30`, "Delete rejected documents automatically" not ticked.
2. Change "Date format" to `dd/MM/yyyy HH:mm`. Click "Save".
3. Open "Tokens", "Notifications", the document "Versions" list and "Admin" > "Audit log".
4. Call `GET /api/admin/settings` and `GET /api/notifications` [verify date fields shape].
5. Set "Date format" to `bad{{`. Click "Save".
6. Set "Rejected document retention (days)" to `-1`. Click "Save".
7. Set retention to `0` and tick the checkbox. Click "Save". Reopen the page.
Expected result: Step 3: all dates now appear like `28/11/2026 01:11`. Step 4: REST dates use the same format. Step 5: error "Invalid date format pattern" (old value stays). Step 6: not accepted ("Retention days must not be negative", or the browser blocks it; min is 0). Step 7: saved, values remain after reopening.
Cleanup: Set the format back to `yyyy-MM-dd HH:mm`, retention 30, untick.

## TC-023 - Audit log view and no way to change records
Outcome: P4-11, P4-23 | Type: Regression | Priority: Medium
Preconditions: `admin` did actions in earlier tests.
Steps:
1. "Admin" > "Audit log". Check columns: When, Actor, Action, Target, Details.
2. Check that entries exist for user creation, deactivate/reactivate and settings change.
3. Try `PUT`, `DELETE`, `PATCH` on `/api/admin/audit` and `/api/admin/audit/1` with the admin session.
Expected result: Step 1-2: entries listed, newest data visible. Step 3: 404 or 405; no record changes. No Edit/Delete button on the page. (Repository-level protection is checked by the automated test suite.)

## G. User View pages

## TC-024 - Browse, create, view, edit a document
Outcome: P4-24, P4-20 | Type: Positive | Priority: High
Preconditions: Logged in as `alice` with permissions in `WS-Direct`.
Steps:
1. Open `/login`, log in. The page "Workspaces" lists workspaces with badge (DIRECT/APPROVAL).
2. Click `WS-Direct`. See "Doc groups" and "Documents".
3. Click "New document". Fill "Title" `Page Test`, "Type", "Destination" `WS-Direct`, "Tags (comma separated)" `a,b`, "Content (Markdown)": 
   ```
   # Heading
   <script>alert(1)</script>
   ```
   ```mermaid
   graph TD; A-->B;
   ```
4. Click "Preview". Then click "Create".
5. On the document page look at the title, status badge, tags, "Versions", "Reviews", "Suggestions", "Change requests".
6. Open "Markdown source".
7. Click "Edit", change the title to `Page Test 2`, save.
8. Click "Export .md" and "Export .zip".
9. Click "Private" in the top bar.
Expected result: Step 4/5: heading rendered; the Mermaid block shows as a diagram (boxes A and B with an arrow); no alert box appears. Step 6: the original text is shown unchanged, including the script line as plain text. Step 7: version 2 listed in "Versions". Step 8: a `.md` file and a `.zip` file download. Step 9: page "My private documents" with "Private groups" section.

## TC-025 - Suggestions, change requests and share on the page
Outcome: P4-20, P4-24 | Type: Positive | Priority: Medium
Preconditions: Document from TC-024; `bob` can view it.
Steps:
1. As `bob` open the document. In "Suggestions" fill "Proposed content" and "Comment". Click "Add suggestion".
2. As `alice` open it and apply the suggestion.
3. As `bob`, in "Change requests" fill "What should change?" and click "Submit change request".
4. Create a private document as `alice` and share it with `bob` (document share control / `POST /api/documents/{id}/share` [verify body]).
Expected result: Each item appears on the page, applying a suggestion creates a new version, and `bob` sees the shared document.

## TC-026 - Output is escaped and forms carry CSRF
Outcome: P4-26 | Type: Permission | Priority: High
Preconditions: Logged in as `alice`.
Steps:
1. Create a document with Title `<b>bold</b><img src=x onerror=alert(1)>`.
2. Open the workspace page, the document page, "Notifications" and (as `admin`) the audit log.
3. Create a token named `<i>x</i>` and look at "Tokens".
4. With the API client, send `POST /tokens` (form post) with the session cookie but without the CSRF token.
5. Send `POST /api/tokens` body `{"name":"x"}` with the session cookie but without the CSRF header.
Expected result: Steps 2-3: the text is shown literally with the tags visible, no bold text, no alert. Steps 4-5: refused (403), no token created.

## TC-027 - Login, logout, and actuator still work
Outcome: P4-27 | Type: Regression | Priority: High
Preconditions: App running.
Steps:
1. Open `/login`. Log in with a wrong password.
2. Log in with the right password.
3. Click "Log out".
4. Call `GET /actuator/health` without login, then as `alice`, then as `admin`.
Expected result: Step 1: "Invalid username or password." Step 2: opens "Workspaces". Step 3: login page with "You have been logged out." Step 4: refused without login (401/redirect), 403 for `alice`, 200 for `admin`.

## H. REST under /api

## TC-028 - REST happy path
Outcome: P4-20 | Type: Positive | Priority: High
Preconditions: Logged in session as `alice` (permissions as in setup); CSRF header set on write calls.
Steps (each should return 2xx and JSON):
1. `GET /api/workspaces`, `GET /api/workspaces/{id}`.
2. `POST /api/workspaces/{id}/doc-groups` body `{"name":"G1","description":"d","publishingMode":"DIRECT"}` [verify fields]; `GET /api/doc-groups/{id}`.
3. `GET /api/document-types`.
4. `POST /api/documents` (create), `GET /api/documents/{id}`, `PUT /api/documents/{id}`, `GET /api/documents/{id}/versions`, `GET /api/documents/{id}/reviews`.
5. `POST /api/documents/{id}/move`, `/approve`, `/reject`, `/disposition`, `/share`, `/suggestions`, `/change-requests` [verify bodies].
6. `POST /api/tokens` body `{"name":"rest-token","expiresInDays":5}`; then `GET /api/tokens`.
7. `GET /api/search?tags=a&tags=b`.
8. `GET /api/documents/{id}/export?format=md` and `?format=zip`.
9. `GET /api/notifications`, `GET /api/notifications/unread-count`, `POST /api/notifications/{id}/read`.
10. `GET /api/users/search?q=al`.
11. `DELETE /api/documents/{id}`.
Expected result: Create calls return 201 with the new item. Step 6: the create answer contains the secret; the list answer does not contain any secret. Step 8: `.md` and `.zip` attachments (header Content-Disposition). Step 9: unread count drops by one after "read". Step 11: success, then GET returns 404.

## TC-029 - REST errors: status codes, no stack traces
Outcome: P4-21 | Type: Negative | Priority: High
Preconditions: As in TC-028.
Steps:
1. Call `GET /api/documents/1` logged out.
2. As `bob`, `PUT` a document he may only view.
3. `GET /api/documents/999999`.
4. `POST /api/documents` with `{}` or a broken JSON `{"title":`.
5. `GET /api/documents/{id}/export?format=pdf`.
6. Delete a document type that is in use, or a doc group that has documents.
7. Create a user with a username that exists (`POST /api/admin/users` as admin).
8. Edit a rejected document (`PUT /api/documents/{id}`).
Expected result: 1: 401. 2: 403. 3: 404. 4: 400 (broken JSON: message "Malformed request body"). 5: 400. 6: 409. 7: 409. 8: 409. Every body is short JSON `{"status":...,"error":...,"message":...}`; none contains "Exception", class names, or stack lines. Note: the outcome also names 422; the code appears to use only 400 for validation (see Mismatches).

## TC-030 - REST permissions same as the service layer
Outcome: P4-22, P4-3 | Type: Permission | Priority: High
Preconditions: `alice` has a private document. `bob` has no rights on it and on `WS-Approval` updates.
Steps:
1. As `bob`, `GET /api/documents/{aliceDocId}`.
2. As `bob`, `GET /api/documents` and `GET /api/search?tags=<tag of private doc>`.
3. As `bob`, `PUT` and `DELETE` that document id.
4. As `bob`, `GET /api/notifications` and `POST /api/notifications/{aliceNotificationId}/read`.
5. As `bob`, `DELETE /api/tokens/{aliceTokenId}`.
Expected result: 1, 3: 404 (hidden) or 403, same wording as for an id that does not exist. 2: the private document is not listed. 4: `bob` sees only his own notifications; marking Alice's gives 404; her unread count is unchanged. 5: 404; Alice's token still works.

## TC-031 - Notifications: own list, mark read, unread count
Outcome: P4-8 | Type: Positive/Permission | Priority: High
Preconditions: `bob` has 2 unread notifications (TC-009 style); `alice` has her own.
Steps:
1. Log in as `bob`. Note the badge number next to "Notifications".
2. Open "Notifications". Click "Mark read" on the first line.
3. Check the line and the badge.
4. Call `GET /api/notifications/unread-count`.
5. Log in as `alice` and compare her list.
Expected result: The marked line turns grey (not bold) and loses its "Mark read" button; badge falls by 1 (disappears at 0). Count API returns the same number. Alice's list holds only her own messages.

## I. Production start-up

## TC-032 - Prod start fails fast with clear message (no console)
Outcome: P4-12 | Type: Negative | Priority: High
Preconditions: A shell without a console/keyboard input (e.g. run with input closed: `./mvnw spring-boot:run -Dspring-boot.run.profiles=prod < /dev/null`). Environment variables `POSTGRES_DB_URL`, `POSTGRES_DB_USER`, `POSTGRES_DB_PWD` not set. Super User values not supplied.
Steps:
1. Start the app as described.
2. Watch the log and note how long until the process ends.
3. Set only `POSTGRES_DB_URL` and `POSTGRES_DB_USER`; start again.
4. Set all three database variables but give no Super User username/password (empty database); start again.
5. With all values given, start again and open `http://localhost:8080/login`.
Expected result: Steps 1-4: the app stops within seconds (does not hang waiting) with a message like "Missing POSTGRES_DB_URL and no console is available to ask for it", "Missing POSTGRES_DB_PWD ..." or "Super User username and password are required but no console is ...". The message does not print any password. Step 5: starts normally; the H2/DB console page is not reachable (404/refused).

---

## Coverage
| Outcome | Test cases |
|---------|-----------|
| P4-1 | TC-001 |
| P4-2 | TC-002 |
| P4-3 | TC-003, TC-004, TC-007, TC-030 |
| P4-4 | TC-005 |
| P4-5 | TC-006 |
| P4-6 | TC-008 |
| P4-7 | TC-009, TC-010, TC-011 |
| P4-8 | TC-031 (and TC-030 step 4) |
| P4-9 | TC-013, TC-014 |
| P4-10 | TC-015 |
| P4-11 | TC-023 (page/REST level only; service level by automated tests) |
| P4-12 | TC-032 |
| P4-13 | TC-019 |
| P4-14 | TC-016, TC-017 |
| P4-15 | TC-022 |
| P4-20 | TC-012, TC-024, TC-025, TC-028 |
| P4-21 | TC-029 |
| P4-22 | TC-030 |
| P4-23 | TC-014, TC-017, TC-018, TC-020, TC-021, TC-022, TC-023 |
| P4-24 | TC-012, TC-024, TC-025 |
| P4-25 | TC-020, TC-021 |
| P4-26 | TC-019, TC-026 |
| P4-27 | TC-027 |
