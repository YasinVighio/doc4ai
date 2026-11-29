---
name: rest-api
description: REST API design rules - resources, HTTP semantics, DTOs, validation, errors, pagination, compatibility. Use when adding or changing REST controllers.
---

# REST API

Existing endpoints and error formats are contracts. Inspect consumers before changing them; breaking changes need developer approval.

## Resources and methods
- Plural nouns, lowercase, hyphenated: `/orders`, `/orders/{orderId}/items`. No verbs in paths, except for real actions that are not CRUD (`POST /orders/{id}/cancel`).
- `GET` read (safe, no side effects), `POST` create/action, `PUT` replace, `PATCH` partial update, `DELETE` remove. `PUT`/`DELETE` are idempotent.

## Status codes
- `200` read/update with body, `201` created (+ `Location` header), `204` success without body.
- `400` malformed/invalid input, `401` not authenticated, `403` not allowed, `404` not found, `409` conflict (duplicate, version), `422` only if the project already uses it for business validation.
- `500` only for unexpected errors; never for validation or business failures.

## DTOs and validation
- Separate request and response DTOs (records are fine). Never expose entities.
- `@Valid` on request bodies; Bean Validation annotations on DTO fields. Business rules in services.
- Do not add or rename response fields casually; additive changes only unless approved.
- Dates ISO-8601 (`2026-11-26T10:15:30Z`), money as decimal string/number with currency, enums as stable strings.

## Errors
- One consistent error body through the central `@RestControllerAdvice`. Reuse the existing shape (or `ProblemDetail`/RFC 9457 on Boot 3 if already in use).
- Include a stable error code and a safe message; never stack traces or SQL.

## Collections
- Paginate any list that can grow (`page`, `size`, sort whitelist). Cap `size`. Return total count when the client needs it.
- Filtering via query parameters validated against a whitelist.

## Controllers
- Thin: map request -> call one service method -> map result -> status. No business logic, no repository calls.
- Path/query variables validated (`@Positive`, `@NotBlank`). Use `@RequestBody`, `@PathVariable`, `@RequestParam` names explicitly if the project compiles without `-parameters`.

## Idempotency and concurrency
- Make retried `POST` safe when the business needs it (idempotency key / unique constraint). Use `409`/`412` for version conflicts when optimistic locking exists.

## Security
- Authorise every endpoint and check object ownership (see `web-security`).

## Avoid
- Returning `null` bodies with `200`; using `200` with an error payload; leaking internal field names; breaking existing clients.
