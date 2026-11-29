---
name: web-security
description: Web application security checklist based on OWASP Top 10 and Spring Security. Use for auth, input handling, sessions, uploads, headers, and every new endpoint or page.
---

# Web Security

Never weaken an existing control to make a feature or test pass.

## Access control (most common defect)
- Enforce authorisation on the server for every endpoint, action, and MCP tool. Hiding a button is not security.
- Check ownership/tenant on every object access (prevent IDOR): load by id **and** owner, or verify after load.
- Deny by default. Use `SecurityFilterChain` bean rules and `@PreAuthorize`/method security (Boot 3 / Spring Security 6 style; do not use `WebSecurityConfigurerAdapter`).

## Input and injection
- Validate type, length, range, format at the boundary (Bean Validation) and again for business rules in the service.
- SQL/JPQL: parameters only (`:name`, `?`, Spring Data derived queries). Never concatenate input into queries, including `ORDER BY` (whitelist columns).
- Do not build OS commands, file paths, or URLs from raw input. Normalise and whitelist paths (path traversal).
- Bind requests to DTOs, not entities (prevents mass assignment).

## Output and XSS
- Escape on output (Thymeleaf `th:text`). Avoid `th:utext`. Return JSON with the right content type.

## Authentication and sessions
- Passwords with `PasswordEncoder` (BCrypt/Argon2). Never log or return them. Generic login errors.
- Keep session fixation protection, secure cookie flags (`HttpOnly`, `Secure`, `SameSite`), sensible timeouts.
- Tokens/keys come from configuration or a secret store, never from code.

## CSRF, CORS, headers
- CSRF protection stays on for browser/session endpoints. Disable only for stateless token APIs, deliberately.
- CORS: explicit origins and methods; never `*` with credentials.
- Keep security headers (CSP, `X-Content-Type-Options`, frame protection, HSTS on HTTPS).

## Files and external calls
- Uploads: limit size, validate type by content and extension allow-list, generate server-side names, store outside web root, never execute.
- Outbound requests from user-supplied URLs: allow-list hosts (SSRF). Avoid open redirects: validate redirect targets.

## Errors, logging, data
- Generic error messages to clients; details only in logs. Never log secrets, tokens, or personal/payment data.
- Collect only needed personal data. Encrypt sensitive data at rest/in transit as the project requires.

## Dependencies
- Do not add dependencies without approval. Check new/changed ones for known CVEs (use the CVE validation tool if available).

## When unsure
- If a change affects authentication, authorisation, or data exposure beyond the requirement, ask the developer.
