# Business Requirements Document (BRD)

## AI Knowledge Management Platform

**Document status:** Draft for stakeholder review\
**Version:** 1.0\
**Date:** 27 November 2026

------------------------------------------------------------------------

## 1. Purpose

This document describes the business goals, scope, users, capabilities,
and high-level business rules for a multi-user knowledge management
platform. The platform will manage Markdown and text-based
organizational knowledge and make authorized knowledge available to AI
agents through a Model Context Protocol (MCP) server.

## 2. Business Background

The organization is moving from traditional software development toward
AI-driven software development. AI agents are expected to support
activities such as:

-   Understanding and analyzing application code.
-   Grooming and analyzing tickets.
-   Assessing feasibility, complexity, and impact of proposed changes.
-   Planning and implementing changes.
-   Reviewing code and test results.
-   Creating and maintaining technical documentation.

These agents require a centralized, governed, searchable, and versioned
knowledge base. The platform will provide that knowledge base while
preserving human control over access, review, publication, and change
management.

## 3. Business Objectives

1.  Establish a centralized repository for organizational knowledge.
2.  Organize knowledge by workspaces and document groups.
3.  Support private working documents and controlled sharing into
    organizational spaces.
4.  Enforce fine-grained, action-level permissions.
5.  Provide document review, approval, publishing, and change-request
    workflows.
6.  Preserve document history where required.
7.  Make authorized content available to AI agents through MCP.
8.  Provide administrators with user, configuration, audit, and
    operational controls.
9.  Support semantic and tag-based document discovery.
10. Provide a maintainable web application suitable for organizational
    use.

## 4. Scope

### 4.1 In Scope

-   User authentication and lifecycle management.
-   Super User bootstrap and administration.
-   User groups and configurable permissions.
-   Workspaces and Document Groups.
-   Workspace-level documents.
-   Private documents and private Document Groups.
-   Document creation, editing, review, approval, rejection, publishing,
    and Change Requests.
-   Document version history.
-   Markdown preview and Mermaid diagram presentation.
-   Document export.
-   Search, including semantic search and tag filtering.
-   MCP access-token management and MCP tools.
-   Audit logging.
-   Application monitoring through Spring Boot Actuator for Super Users.
-   Development and production bootstrap behavior.
-   Scheduled cleanup of rejected documents.

### 4.2 Out of Scope Unless Separately Approved

The following have not been specified as requirements and must not be
assumed:

-   Integration with a particular source-control provider.
-   Automatic ingestion of source-code repositories.
-   Automatic execution of AI agents.
-   A specific external identity provider or single sign-on provider.
-   A specific notification provider or delivery channel.
-   A particular cloud hosting platform.

## 5. Stakeholders and Actors

### 5.1 Super User

The Super User bootstraps and administers the platform. Super User
capabilities include:

-   Creating and managing users and groups.
-   Managing workspaces and Document Groups, subject to the applicable
    rules.
-   Configuring application-wide settings.
-   Updating any user's password.
-   Managing rejected-document retention settings.
-   Viewing operational diagnostics through authorized Actuator
    endpoints.
-   Accessing audit records where permitted.

### 5.2 Regular User

A regular user works with private and organizational documents according
to assigned permissions. A regular user may:

-   Create and manage private documents and private Document Groups.
-   Access workspaces and Document Groups for which they have
    permission.
-   Create, view, update, or perform other permitted document actions.
-   Participate in reviews and Change Requests where authorized.
-   Generate and manage their own MCP access tokens.

### 5.3 AI Agent / MCP Client

An AI agent connects to the MCP server using an access token generated
by a user in User View. The agent operates with the permissions of the
user associated with that token. MCP does not grant additional
privileges.

## 6. Business Information Structure

The organizational structure is:

``` text
Workspace
├── Workspace-level Documents
└── Document Group
    └── Documents
```

A Document Group is a mini-workspace within a Workspace.

Users may also have private resources outside the organizational
hierarchy:

``` text
User
├── Private Documents
└── Private Document Groups
    └── Private Documents
```

Private documents and private Document Groups are not organizational
workspace resources until shared into an organizational destination.

## 7. Business Requirements

### BR-01: Centralized Knowledge Management

The platform shall provide a centralized repository for Markdown and
text-based knowledge.

### BR-02: Multi-user Access

The platform shall support multiple users with access controlled through
configurable user groups and permissions.

### BR-03: Fine-grained Authorization

Permissions shall be configurable per entity and per action. The system
shall not rely on fixed, hardcoded business roles such as Editor or
Reviewer. Those names may be used for user-created groups, but their
permissions are configurable.

### BR-04: Workspace and Document Group Organization

The platform shall support Workspaces, Document Groups within
Workspaces, and documents directly within Workspaces.

### BR-05: Document Group Permission Precedence

A Document Group shall act as a permission boundary. Its permissions
take precedence over Workspace-level permissions for documents and
entities within that Document Group.

### BR-06: Private Knowledge

Users shall be able to create private documents and private Document
Groups. Private resources shall be accessible to their owner unless
shared.

### BR-07: Controlled Sharing

Users may share private documents or private Document Groups into a
Workspace or a Document Group if they have Create Document permission in
the destination. The destination's permissions and publishing workflow
apply after sharing. Sharing a private Document Group into a destination
Document Group makes its documents part of that destination group.

### BR-08: Document Review and Publishing

The platform shall support direct publishing and approval-based
publishing, according to the settings of the destination Workspace or
Document Group. Document Group settings take precedence for documents in
that group.

### BR-09: Multiple Reviewers

Multiple reviewers may participate in a review. Approval by one assigned
reviewer is sufficient to approve the document. The exact interaction of
a rejection with another reviewer's approval remains an open workflow
detail if it is not otherwise resolved by the product owner.

### BR-10: Suggestions During Review

Authorized users may add suggestions. Suggestions applied while a
document is pending review update the existing pending document; they do
not create a separate document or a new document version.

### BR-11: Document Change Requests

Authorized users may submit Change Requests against documents, including
documents that have already been published. A Change Request may be
addressed to a specific user, eligible users in the relevant Document
Group, or eligible users in the Workspace for a workspace-level
document. Recipients must independently have Update permission; being a
recipient does not grant permission.

### BR-12: Document History

Changes to approved/published documents in a Workspace or Document Group
shall create a new document version. Previous versions must be retained.
Pending-review suggestion application is an exception and updates the
existing pending document without creating a new version.

### BR-13: Search and Discovery

Users shall be able to search documents they are authorized to access.
Search shall support semantic search and tag-based filtering. Search
must not expose inaccessible documents.

### BR-14: MCP Access

The platform shall expose document, Workspace, and Document Group
operations through MCP. Every MCP operation shall enforce the same
authorization rules as User View.

### BR-15: User Lifecycle

Deactivation and deletion shall be separate operations. Deactivation
revokes the user's MCP tokens and removes their sessions. Their assigned
approvals and Change Requests remain as they are.

Deletion shall revoke/delete tokens and sessions, delete all private
resources, and preserve organizational resources already shared into
destinations. Pending approvals remain available to users with the
appropriate permissions. Change Requests responsible for the deleted
user become unassigned Change Requested items requiring reassignment by
an authorized user.

### BR-16: Administrative Controls

The Super User Admin Panel shall support application-wide date
formatting settings, password updates for any user, and
rejected-document retention configuration.

### BR-17: Rejected Document Cleanup

The Super User shall configure a global retention period for rejected
documents. A scheduled cleanup job shall delete rejected documents after
the configured period, subject to the user's selected retention
disposition where applicable.

### BR-18: Auditability

Important actions shall be recorded in audit logs. Access to audit logs
shall be permission-controlled. Audit records shall cover user and
permission changes, token operations, document lifecycle actions,
administrative password updates, and Workspace/Document Group
operations.

### BR-19: Operational Monitoring

The Super User shall have access to authorized Spring Boot Actuator
diagnostics, including thread information/dumps, heap dumps, memory
usage, health, and metrics.

### BR-20: Environment Bootstrap

The application shall support development and production bootstrap
behavior. Development is the default environment when no environment is
specified. Production shall obtain database configuration from
environment variables or interactive console prompts and shall validate
the database connection before continuing. The database server
address (`host:port`) and the database name are supplied separately.

## 8. Business Rules and Constraints

1.  Workspaces cannot be deleted.
2.  Document Groups may be deleted only when they contain no documents.
    Documents must first be moved to the Workspace level or another
    Document Group.
3.  Deleting a User Group must not delete its users. Users are
    reassigned to the Default View Only User Group.
4.  The Default View Only User Group is not assumed to be automatically
    seeded; the Super User creates groups after bootstrap.
5.  A Document Group's permissions override Workspace permissions for
    resources inside that group.
6.  A user must have Create Document permission in a destination to
    share a private document or private Document Group into it.
7.  Sharing is subject to the destination's publishing workflow; it
    cannot bypass approval.
8.  A Change Request recipient must independently have Update
    permission.
9.  A Change Request's recipient scope does not grant authorization.
10. MCP calls execute as the user represented by the access token.
11. A blank MCP token expiration means lifetime validity until revoked
    or invalidated by user deactivation/deletion.
12. A token with a specified expiration becomes invalid at that time.
13. Revoked tokens are deleted.
14. User deactivation and deletion have different consequences.
15. Private resources are deleted when their owner is deleted.
16. Organizational documents already shared into a Workspace or Document
    Group are not owned by the original user and remain in the
    destination when that user is deleted.
17. A Document Group cannot be deleted while it contains documents.
18. The rejected-document retention setting is global and applies to all
    rejected documents.

## 9. User Experience Requirements

The web interface shall be called **User View**. The Super User also has
an Admin Panel within the application.

-   Server-side page rendering shall use Thymeleaf.
-   The UI shall use Bootstrap, jQuery, and JavaScript.
-   The visual theme shall be dark, in the style of GitHub's dark mode,
    with blue accents (changed from blue and white on 29 November 2026).
-   User lookup for adding/searching users shall provide autocomplete
    matching both name and username, showing no more than 10 matching
    users.
-   Document preview shall be the default document viewing mode.
-   Mermaid diagrams shall be replaced in preview by clickable
    links/placeholders. Selecting one opens a zoomable and pannable
    modal showing the complete diagram.
-   Original Markdown, including Mermaid source, shall remain unchanged
    for export and MCP retrieval.

## 10. Technology Constraints

The agreed technology stack is:

-   Java
-   Spring Boot
-   Spring Framework
-   Spring Data JPA
-   PostgreSQL or MySQL
-   pgvector for embeddings and semantic search
-   MCP server
-   Thymeleaf
-   Bootstrap
-   jQuery
-   JavaScript

## 11. Non-functional Business Expectations

-   Security: enforce authentication and authorization consistently
    across User View and MCP.
-   Maintainability: use clear, consistently structured application code
    and centralized configuration.
-   Auditability: record important business and administrative
    operations.
-   Reliability: validate database connectivity during production
    bootstrap.
-   Data integrity: preserve required document versions and workflow
    history.
-   Operational visibility: provide authorized health, metrics, thread,
    and memory diagnostics.
-   Search relevance: support semantic and tag-based retrieval while
    enforcing access control.

## 12. Open Items Requiring Product-owner Confirmation

These are deliberately not invented:

1.  Exact semantics of user deactivation versus deletion for login,
    ownership display, and reactivation.
2.  Whether a rejection by any reviewer immediately rejects a document
    even if another reviewer has approved it. The confirmed rule is that
    one approval is sufficient; rejection precedence is not fully
    specified.
3.  Whether rejected documents kept privately are exempt from the global
    cleanup period, or whether the cleanup period applies to every
    rejected document regardless of disposition. The user has confirmed
    the retention setting applies globally to rejected documents, but
    the exact interaction with the private-retention choice should be
    confirmed.
4.  Whether every edit to a published document creates a version
    immediately, or whether edits are staged and a version is created on
    save/publish.
5.  The exact action/permission catalogue and complete matrix. The
    business rule is fine-grained per action; the full matrix should be
    transcribed from the approved permission catalogue.
6.  Audit log retention duration and the policy for protecting audit
    records against modification/deletion.
7.  Exact date formatter options (for example, date pattern, time
    pattern, and timezone).
8.  Whether Document Group settings can be changed after documents have
    been published and how existing documents are affected.
9.  The precise approval workflow behavior after a document is rejected
    and then resubmitted.
10. Exact user notification behavior for assignments, approvals, Change
    Requests, and cleanup events.

## 13. Acceptance at Business Level

The platform is acceptable at the business level when:

-   Users can access only resources and actions permitted to them.
-   Workspaces, Document Groups, private resources, and sharing behave
    according to the hierarchy and precedence rules.
-   Publishing and approval follow the destination's settings.
-   Change Requests can be assigned and reassigned without granting
    permissions implicitly.
-   Required document history is retained.
-   MCP operations enforce the same permissions as User View.
-   User deactivation and deletion follow their distinct lifecycle
    rules.
-   Administrative settings and audit controls are available to
    authorized users.
-   Production bootstrap validates configuration and database
    connectivity before application initialization.
