---
name: thymeleaf
description: Thymeleaf template rules for safe, simple, testable server-rendered pages. Use when editing HTML templates, forms, fragments or messages.
---

# Thymeleaf

## Principles
- Templates present data; they do not decide business rules. Prepare model attributes in the controller (or a presentation service).
- Keep expressions short. If an expression needs more than one condition or a method chain, compute it in Java and expose a simple attribute.
- Reuse fragments (`th:replace`/`th:insert`, layout) instead of copying HTML. Follow the existing layout and fragment names.

## Safety
- Use `th:text` (escaped). Use `th:utext` only for content already sanitised and trusted; say why in a short comment.
- Never put untrusted data into inline JavaScript without `th:inline="javascript"` escaping; prefer `data-*` attributes.
- Forms use `th:action="@{...}"` so the CSRF token is added automatically (with Spring Security). Never disable CSRF for pages.
- Build URLs with `@{...}` (context-path safe, encoded). No string-concatenated URLs.
- Do not render secrets, internal IDs not meant for the user, or stack traces.

## Forms
- `th:object` + `th:field` for binding; show errors with `#fields.hasErrors` / `th:errors`.
- Post-Redirect-Get after successful POST; flash attributes for success messages.
- Each input has a visible `<label for>`.

## Text and i18n
- User-facing text from `messages.properties` (`#{key}`) when the project uses it; keep keys business-named (`order.cancel.confirm`).
- Do not scatter hardcoded text if the page already uses message keys.

## Testability
- Give every new interactive element (button, link, input, form, table) a stable `id` or `data-testid` named by business purpose (`id="cancel-order-button"`). Do not rely on position or styling classes.
- Existing elements: do not rename ids/test ids (UI automation depends on them).

## Conditionals and iteration
- `th:if`/`th:unless` for simple presence checks. Use `?.` safe navigation. Prefer `th:each` over manual loops; show an empty-state message.
- Do not use `th:block` nesting deeply; extract a fragment.

## Avoid
- Business calculations, date arithmetic, or permission logic in templates (permission display via `sec:authorize` is fine; enforcement stays on the server).
- Copy-pasted markup, inline styles/scripts when the project has CSS/JS files, new frontend frameworks.
