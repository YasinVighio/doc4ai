# Coding Standards

How code must be written. Required reading for every agent that creates or changes code.
How the AI *works* (tools, questions, limits, tokens) is in `working-standards.md`, not here.

Goal: code that looks like a careful senior developer wrote it for teammates. Simple, readable, boring.
Existing project conventions and formatter (`.editorconfig`, formatter config, neighbouring files) win over this file. If they conflict, follow the project and mention it in the report.

---

## 1. Write Human-Like Code

- Write for the next reader. Clarity beats cleverness, brevity, and "elegance".
- Straight-line code, one idea per statement, early returns, shallow nesting.
- Solve the problem asked, with the least code that is still clear. No speculative flexibility.
- Reuse what the project already has before writing anything new.

Avoid these typical AI-generated habits:

- Comments that restate code; Javadoc on private or obvious members; banner or section comments.
- Wrapper/helper/utility classes for one use; `*Util`, `*Helper`, `*Manager`, `*Impl` with a single implementation and no reason.
- Interfaces "for testability" with one implementation.
- Defensive null checks and try/catch around code that cannot fail.
- Builders, Optionals, streams, generics, or design patterns used to look sophisticated.
- Long chains and nested ternaries.
- Catch-all `catch (Exception e)` that logs and continues.
- Renaming or reformatting unrelated code.

## 2. Naming

Names come from the business. Use the words in the BRD/FSD and the existing domain (`invoice`, `refund`, `shipment`), not technical filler.

**Length:** variables 1-3 words, methods 2-4 words, classes 2-4 words. Roughly 6-30 characters. If a name needs more, the method does too much or a parameter is missing.

| Too short | Too long | Good |
|---|---|---|
| `d`, `tmp`, `res`, `cust`, `mgr`, `x1` | `getAllActiveCustomersWithPendingOrdersFromLastThirtyDays` | `findCustomersWithPendingOrders(period)` |
| `proc()` | `calculateTotalAmountIncludingTaxAndDiscountForOrder` | `calculateOrderTotal()` |
| `lst` | `listOfUserAccountEntities` | `accounts` |

Rules:

- Classes: nouns (`RefundService`, `OrderValidator`). Methods: verb + business object (`calculateRefund`, `cancelOrder`).
- Booleans read as a fact: `isActive`, `hasPendingOrders`, `canCancel`. Never negative names (`isNotValid`).
- Collections are plural (`orders`); maps say what maps to what (`priceByProductId`).
- `find...` may return nothing (Optional/empty). `get...` must exist or throws. `create...`, `calculate...`, `validate...`, `is/has/can...` keep these meanings.
- Do not use vague words: `process`, `handle`, `execute`, `doIt`, `data`, `info`, `item`, `obj`, `manager`, `helper`, `util`, `temp`.
- Do not repeat the class in the member (`order.getOrderStatus()` -> `order.getStatus()`).
- No type in the name (`orderList`, `strName`). No abbreviations except `id`, `url`, `dto`, `http`, `json`.
- Single-letter names only for a loop index or a lambda parameter in a one-line lambda.
- Constants `UPPER_SNAKE_CASE`; packages lowercase; database objects `lower_snake_case`.
- Test methods: `shouldRejectRefund_whenOrderIsAlreadyCancelled`.

## 3. Spacing and Layout

Blank lines are part of the code. They separate steps so the method reads like paragraphs.

- One blank line between methods, and between groups of fields, constructors, and methods.
- Inside a method, one blank line between logical steps, typically: validate -> load -> decide -> change -> save -> return.
- Keep lines of the same step together (no blank lines inside a 2-3 line step).
- Blank line after a guard-clause block, after any multi-line block (`}`), and before the final `return` when the method has more than 3 statements.
- Never two or more consecutive blank lines. No blank line directly after `{` or before `}`.
- One statement per line. One declaration per line.
- Spaces: `if (x)`, `a + b`, after commas; none inside parentheses.
- Max line length 120. Wrap before `.` in chains; one call per line when a chain has more than 2 calls; continuation indent 8 spaces.
- Annotations on their own line above the member.
- Member order: constants, fields, constructor, public methods, private methods (in the order they are called).
- Tests: Arrange / Act / Assert separated by one blank line each.

```java
public Refund requestRefund(RefundRequest request) {
    Objects.requireNonNull(request, "request is required");

    Order order = orderRepository.findById(request.orderId())
            .orElseThrow(() -> new OrderNotFoundException(request.orderId()));

    if (order.isCancelled()) {
        throw new RefundNotAllowedException(order.getId(), "Order is already cancelled");
    }

    BigDecimal refundAmount = calculateRefundAmount(order, request.itemIds());
    Refund refund = Refund.createFor(order, refundAmount);

    return refundRepository.save(refund);
}
```

## 4. Comparisons and Null Handling

- Null checks use `Objects`: `Objects.isNull(x)`, `Objects.nonNull(x)`, `Objects.requireNonNull(x, "message")`. Never `x == null` / `x != null`.
- Compare against a constant with the constant on the left: `1 == status`, `Status.ACTIVE == status`, `"ACTIVE".equals(value)`. Do not apply this to null checks.
- Check null only at boundaries (public API input, external data, repository results that may be absent). Do not null-check values the contract already guarantees.
- Return an empty collection, not null. Use `Optional` only as a return type for "maybe absent", never for fields or parameters.

## 5. Methods and Classes

- A method does one thing at one level of abstraction. Aim for 25 lines or fewer, 4 parameters or fewer, nesting depth 2 or less.
- Use guard clauses and early returns instead of nested `if`.
- Split a method only when the pieces have a clear business name. Do not split just to shorten.
- Classes have one responsibility. Prefer constructor injection with `final` fields. No field injection.
- Prefer immutability: `final` fields, records for DTOs/value objects when the Java version allows.
- Keep visibility as narrow as possible. Package-private/private by default.
- Prefer composition over inheritance. Add an interface or pattern only when there are 2+ real implementations or a real boundary.

## 6. Control Flow, Streams, Literals

- Streams for simple filter/map/collect. Use a loop when there is state, early exit, or more than 3 steps.
- No nested streams, no nested ternaries, no side effects inside stream operations.
- No magic numbers or repeated string literals: use a named constant, an enum for fixed business states, or configuration.
- Constants live in the class that owns the concept. No giant global constants class.
- Money uses `BigDecimal`; time uses `java.time` and an injected `Clock` when behaviour depends on "now".
- Repeated user/business messages are centralised (constants or message properties).

## 7. Exceptions and Logging

- Detect and throw at the lowest layer where the problem is known. Use meaningful, specific exceptions; `IllegalArgumentException` for bad arguments; a domain exception for business-rule failures.
- Never swallow exceptions. Catch only to recover, translate (keep the cause), or clean up.
- Do not log and rethrow. Log once, at the boundary that handles it.
- HTTP error mapping lives in the existing `@RestControllerAdvice`/`@ControllerAdvice`. Do not leak stack traces or internals.
- Use the project's logger (SLF4J), parameterised messages, correct levels. No `System.out`, no `printStackTrace()`.
- Never log secrets, tokens, passwords, personal or payment data.

## 8. Comments

- Default is no comment. The code and names explain *what*.
- Comment only *why* something non-obvious exists (business rule source, workaround, trade-off). Keep it to 1-2 lines.
- No commented-out code. No TODO without a ticket/reason.
- Javadoc only for public API where the contract is not obvious from the signature.

## 9. Layers and Design

- Controller: HTTP in/out, validation, delegate. No business logic.
- Service: business rules and transactions. Repository: persistence only. Template: presentation only.
- REST controllers and MCP tools are separate entry points that call the same service. Never duplicate business logic.
- DTOs at the boundary; do not expose entities.
- Transactions: `@Transactional` on service methods that need atomicity; keep them short; no remote calls inside.
- Preserve public contracts (endpoints, payloads, status codes, tool schemas) unless the approved requirement changes them.

## 10. Security Minimums (details in `web-security` skill)

- Validate all input at the boundary. Parameterised queries only. Encode output.
- Authorise on the server for every action, including ownership checks.
- No hardcoded secrets or environment-specific values.
- Never weaken or bypass an existing security control.

## 11. Tests (shared rules; test-specific rules are in the junit-writer agent)

- JUnit 5, AssertJ if the project uses it. Test behaviour and business outcomes, not private details.
- Assert real results (returned values, persisted state, HTTP status and body). A test that cannot fail is not a test.
- Deterministic and independent: no sleeps, no shared mutable state, no real clock or network.
- Never delete, disable, or weaken a test to make a build pass.

## 12. Self-Review Checklist (run on your own diff before reporting)

1. Does every name say what the business thing is, and is it neither cryptic nor long?
2. Are blank lines separating steps; no double blanks; lines within 120 chars?
3. Null checks use `Objects.*`; constants on the left?
4. Methods short, flat, single-purpose? Any clever code I should simplify?
5. Any comment that restates code, unused import/variable, leftover debug, commented-out code?
6. Any new abstraction, dependency, config, or file that was not required?
7. Exceptions thrown low, never swallowed, causes kept? Nothing sensitive logged?
8. Business logic duplicated anywhere? Existing code reused?
9. Unrelated lines changed? Revert them.
10. Is the diff the smallest one that fully meets the requirement?
