# AI Agents

Agents for Java / Spring Boot work in VS Code and IntelliJ (GitHub Copilot custom agents).

## Layout

```
orchestrator.agent.md              BRD + FSD -> outcomes -> briefs -> drives the agents below
junit-writer.agent.md              tests from business outcomes (red first)
feature-implementer.agent.md       code that makes all tests pass
test-case-writer.agent.md          human-readable manual test cases (run by orchestrator last)
automation-test-case-writer.agent.md   MANUAL: diff -> automation cases with click paths for Playwright
bug-fixer.agent.md                 root cause + fix + regression tests
refactorer.agent.md                behaviour-preserving cleanup
standards/coding-standards.md      HOW CODE IS WRITTEN (naming, spacing, null rules, etc.)
standards/working-standards.md     HOW THE AI WORKS (tools, questions, limits, token economy)
skills/<name>/SKILL.md             java, spring-boot, thymeleaf, tomcat, web-security, rest-api,
                                   hibernate, orm, spring-data-jpa, mcp, mysql, postgresql
```

Who must read what:

| Agent | working-standards | coding-standards | skills |
|---|---|---|---|
| orchestrator | yes | checklist only | no |
| junit-writer | yes | yes | as needed |
| feature-implementer, bug-fixer, refactorer | yes | yes | as needed |
| test-case-writer, automation-test-case-writer | yes | no (no code written) | no |

## Install in a project

Copy into the project:

```
.github/agents/*.agent.md
.github/standards/
.github/skills/
```

Agents refer to this location as `<AI_HOME>` (`.github/`) and locate it once with a file search. Add `.ai-work/` to `.gitignore` (temporary hand-off files).

## Typical flow

1. Select `orchestrator`; give BRD path, FSD path, and a one-line goal. Both documents are mandatory.
2. Answer its questions and approve the outcomes table (the contract for tests).
3. It runs `junit-writer` -> `feature-implementer` -> verifies -> `test-case-writer` and reports.
4. After you review the implementation, select `automation-test-case-writer` manually. It reads the diff and writes the hand-off file for your Playwright agent.

`bug-fixer` and `refactorer` are used directly.

`feature-implementer` can also bootstrap a new project ("bootstrap a new project"): it asks for coordinates, versions and capabilities, takes versions from start.spring.io metadata, gets your approval, generates the skeleton and verifies it with a build.

## Why token use stays low

- Shared rules live in two files, not repeated in every agent. Agents stay short.
- Skills load only when the task touches them (progressive loading).
- The orchestrator hands each agent a small brief file (max ~120 lines) with only what that agent needs; agents exchange paths and short reports, never pasted documents.
- Search-then-read-ranges, no re-reading, quiet build output, short reports (all in working-standards).

## Tools: VS Code and IntelliJ

Agent frontmatter uses the cross-IDE aliases first. Unknown tool names are ignored by the IDE, so product-specific names can sit next to them safely.

| Capability | Alias (VS Code + JetBrains) | VS Code specific name | Used by |
|---|---|---|---|
| Read files | `read` | `read/readFile` | all |
| Search files/text | `search` | `search/textSearch`, `search/fileSearch`, `search/codebase` | all |
| Edit / create files | `edit` | `edit/editFiles`, `edit/createFile` | all |
| Run terminal / Maven / git | `execute` | `execute/runInTerminal`, `execute/getTerminalOutput` | all |
| Invoke another agent | `agent` | `agent/runSubagent` | orchestrator (+ exploration in code agents) |
| Task list | `todo` | `todo` | all |
| Fetch web docs | `web` | `web/fetch` | feature-implementer |
| Ask the developer | - | `vscode/askQuestions` | all |
| Compile problems | - | `read/problems` (legacy `get_errors`) | code agents |
| CVE check | - | `validate_cves` (if provided) | code agents |

Notes:
- VS Code: all of the above work. Restrict an agent's subagents with `agents: [...]` (used by the orchestrator).
- IntelliJ / JetBrains: custom agents are in preview. Aliases apply; the VS Code-specific names are ignored. Where no ask-questions tool exists, agents ask in chat as a numbered list and stop. Where subagents are unavailable, the orchestrator prints the exact prompt for each next agent (briefs are files, so nothing is lost).
- Tool restrictions are only partially enforced: agents that must not touch production code (`junit-writer`, `test-case-writer`, `automation-test-case-writer`) have `edit`, so their limits are enforced by instructions. Review their diffs.
- Check your IDE's tool picker once to confirm names; the docs: VS Code custom agents and GitHub "Custom agents configuration".
