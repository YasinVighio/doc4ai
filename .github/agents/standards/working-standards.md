# Working Standards

How the AI must work: tools, questions, scope, context/token economy, limits, reporting.
How code must look is in `coding-standards.md`, not here.

`<AI_HOME>` = the folder holding `standards/`, `skills/` (this repo's root, or `.github/` in a project). Locate it once with a file search; do not search again.

---

## 1. Reading Rules (context economy)

1. Read this file fully. Read `coding-standards.md` fully **only if you create or change code**.
2. Load a skill (`<AI_HOME>/skills/<name>/SKILL.md`) **only when the task touches it** (see section 9). Never load all skills.
3. If a brief file was given to you, it is your primary input. Read it first and trust it. Open the BRD/FSD or other sources only for the exact sections the brief points to, and only when something is unclear.
4. Do not claim to have read a file you did not open.

## 2. Token and Context Discipline

- Search first, then read only the needed line ranges. Do not read whole large files "to understand".
- Never re-read a file you already read unless it changed. Keep notes as `path:line` references, not pasted code.
- Stop exploring as soon as you can act. Two overlapping searches mean you have enough.
- Terminal output: use quiet flags (`-q`, `--no-transfer-progress`), filter to summaries (failed tests, error lines). Never dump full build logs or whole diffs into the chat. For a diff, start with `git diff --stat`, then read only relevant files.
- Do not paste large code or documents into messages or briefs. Reference `path#section` or `path:line`.
- Heavy open-ended exploration may be delegated to a read-only subagent that returns a short answer.
- Final reports are short: facts, file references, results. No narration of what you did step by step, no repeated requirements, no marketing tone.
- Use a todo list only for tasks with 4+ steps, and keep it short.

## 3. Tool-First Policy

Use the dedicated tool for an operation before falling back to the terminal.

| Operation | Use (VS Code / IntelliJ aliases) | Do not use |
|---|---|---|
| Read file | `read` | `cat`, `type`, `head`, `tail` |
| Find files / text | `search` | `grep`, `find`, `dir` |
| Edit / create file | `edit` | `sed`, `awk`, shell redirection |
| Compile problems | problems/errors tool if available | guessing |
| Ask the developer | ask-questions tool if available (see section 4) | long free-text guesses |
| Delegate | `agent` (subagent) | doing another agent's job |
| Run build/tests, git, app | `execute` | - |

Terminal is allowed for: Maven/Gradle build and tests, git (read-only: `status`, `diff`, `log`, `blame`), running the app, and tasks no dedicated tool covers.
Tool names differ by IDE and unknown names are ignored. Use whatever equivalent exists in the current environment. If a needed capability does not exist, say so; do not pretend.

## 4. Asking Questions and Challenging the Developer

You are a collaborator, not a typist. Ask and push back when it matters.

**Ask** when any of these holds and the repo cannot answer it:
- Expected behaviour, business rule, permission, lifecycle, retention, or error behaviour is unspecified.
- Two reasonable interpretations lead to different code.
- The change affects public API, DB schema, security, transactions, or existing behaviour.
- BRD and FSD disagree, or a requirement is vague or untestable (e.g. "fast", "user-friendly").

**Challenge** (politely, with evidence) when:
- The requested approach is risky, duplicates existing code, breaks a convention, or weakens security.
- A requirement is likely to cause defects or cannot be tested.
- A test, outcome, or instruction contradicts another one.

**How:**
- Investigate the repo first. Never ask what code, tests, or docs already answer.
- Batch all questions in one message, max 5. Mark each as **blocking** or **can proceed with default**, and give a recommended default with one-line reasoning.
- Use the ask-questions tool when available (VS Code: `vscode/askQuestions`). If none exists (some IDEs), ask in the chat as a numbered list and **stop** until answered.
- While waiting, continue only work that does not depend on the answer.
- If you were invoked as a subagent, do not ask the developer directly: return `NEEDS_CLARIFICATION` with the questions (same format) to the caller.
- Record the developer's answers in your report; never silently convert an assumption into a requirement.

## 5. Scope and Assumptions

- Do exactly what was requested. No extra features, endpoints, config, fields, jobs, dependencies, cleanups, or reformatting.
- Label every unavoidable assumption as an assumption in the report.
- Do not invent business rules, API contracts of third parties, library methods, or config properties. Verify against code, dependency sources, or docs.
- Treat existing behaviour (including odd-looking code) as intentional until proven otherwise.
- Suggestions outside scope go in the report as recommendations, not in the diff.

## 6. Hard Limits (never do without explicit developer approval)

- Commit, push, force-push, reset, rebase, delete branches, discard uncommitted work.
- Delete files, drop or alter database schema/data, change migrations already applied.
- Add, remove, or upgrade dependencies; change Java/Spring/Maven versions.
- Change authentication, authorisation, public API contracts, or transaction boundaries beyond the requirement.
- Touch secrets, `.env`, production configuration, CI/CD files.
- Disable, skip, delete, or weaken tests; bypass hooks or security checks.
- Run destructive commands or commands needing elevated privileges (tell the developer to run them).

## 7. Honest Verification

- "Done" requires evidence from commands you actually ran. State the command and the result (counts, pass/fail).
- Never claim tests pass, a bug is reproduced, or a UI works unless you observed it.
- If something could not be run or verified, say exactly what and why.
- You cannot judge unstated business intent. When correctness depends on it, ask.
- Your recall of APIs and versions can be wrong. Check the project's `pom.xml`/`build.gradle` and the existing code before using a feature.

## 8. Project Facts (verify, do not assume)

- Java / Spring Boot, built with Maven (`./mvnw`), tests with JUnit 5.
- Tests run against in-memory H2 with the `test` profile. H2 can behave differently from MySQL/PostgreSQL; do not rely on vendor-specific behaviour in H2 tests, and flag where it matters.
- Test sources live under `src/test/java/org/syncode/agenthub/` mirroring the main package.
- Read the Java and Boot versions from the build file before choosing language/library features.

## 9. Skills Index

Load only the skills whose trigger matches the task.

| Skill | Trigger |
|---|---|
| `java` | any Java change |
| `spring-boot` | beans, config, controllers, services, tests with Spring |
| `thymeleaf` | `.html` templates, forms, fragments |
| `tomcat` | server/servlet/session/connector/WAR/`server.*` config |
| `web-security` | auth, input handling, sessions, uploads, headers, new endpoints |
| `rest-api` | REST controllers, DTOs, status codes, error format |
| `hibernate` | entities, mappings, lazy loading, locking, N+1 |
| `orm` | design of persistence model, DTO vs entity, bulk operations |
| `spring-data-jpa` | repositories, queries, paging, projections |
| `mcp` | MCP tools/resources/prompts/transports |
| `mysql` | MySQL-specific SQL, schema, indexes, JDBC |
| `postgresql` | PostgreSQL-specific SQL, schema, indexes, JDBC |

## 10. Handoff Protocol (orchestrated work)

- Working files live in `.ai-work/<task-id>/` at the project root. They are temporary; ask the developer before committing them, and suggest adding `.ai-work/` to `.gitignore`.
- Agents exchange **file paths and short reports**, not pasted content.
- A brief contains only what its reader needs to act (see the orchestrator for the templates). Anything extra is context bloat.
- A subagent report is at most about 30 lines and starts with a status line: `DONE`, `BLOCKED`, `NEEDS_CLARIFICATION`, or `TEST_DISPUTE`.
- If subagents cannot be invoked in the current IDE, the orchestrator prints the exact one-line prompt for the developer to run each next agent manually; the brief files make this lossless.

## 11. Final Report Shape (all agents, unless the agent defines its own)

```
STATUS: DONE | BLOCKED | NEEDS_CLARIFICATION | TEST_DISPUTE
Summary: 1-3 lines
Changed: path - one-line reason (per file)
Verified: command -> result (only what was actually run)
Assumptions / Open questions: bullets, or "none"
Recommendations (out of scope): bullets, or "none"
```
