---
name: java
description: Java language rules for readable, modern, safe code. Use for any Java change. Check the project's Java version first.
---

# Java

Check the Java version in `pom.xml`/`build.gradle` before using a feature.

## Language
- Records for immutable DTOs/value objects (Java 16+). Plain classes for entities.
- `switch` expressions and pattern matching for `instanceof` only when they remove noise (version permitting).
- `var` only when the type is obvious from the right-hand side.
- Text blocks for multi-line SQL/JSON in tests. No string concatenation in loops.
- Enums for fixed business states; give them behaviour only if it removes `switch` duplication.

## Types and values
- Money: `BigDecimal` (construct from `String`, compare with `compareTo`, set scale and `RoundingMode` explicitly). Never `double`/`float`.
- Time: `java.time` only (`Instant` for moments, `LocalDate` for dates, `ZonedDateTime` when zone matters). No `Date`/`Calendar`. Inject `Clock`.
- IDs: `Long` for DB ids, `UUID` when the project uses it. Do not use `int` for ids.
- Compare objects with `equals`, enums with `==`, strings with `"CONST".equals(x)`.

## Collections
- Program to `List`/`Set`/`Map`. Return unmodifiable or copied collections from public methods (`List.copyOf`, `stream().toList()`).
- Return empty collections, never null. Use `Map.getOrDefault`, `computeIfAbsent` instead of check-then-put.
- Use `EnumMap`/`EnumSet` for enum keys.

## Resources and errors
- `try-with-resources` for every `AutoCloseable`.
- Specific exceptions; unchecked for programmer/business errors. Keep the cause when wrapping.
- Never catch `Throwable`/`Error`. Never swallow `InterruptedException` (restore the interrupt flag).

## Objects
- Override `equals`/`hashCode` together or not at all. Entities: see `hibernate` skill.
- Immutable by default: `final` fields, no setters unless the framework requires them.
- No mutable static state. No singletons by hand; use Spring beans.

## Concurrency
- Avoid shared mutable state. Prefer immutable objects and the framework's thread model.
- Use `java.util.concurrent` types, not `synchronized` blocks scattered in code. Do not start raw threads in Spring apps.

## Optional / Streams
- `Optional` as return type only. Never `Optional.get()` without a presence check; prefer `orElseThrow`.
- Streams only for simple pipelines (see `coding-standards.md` section 6).

## Avoid
- Reflection, `sun.*` internals, finalizers, `Object[]`/raw types, `instanceof` chains where polymorphism is simple.
- Lombok unless the project already uses it; never `@Data` on entities.
