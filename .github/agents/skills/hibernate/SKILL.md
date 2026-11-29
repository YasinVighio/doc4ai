---
name: hibernate
description: Hibernate/JPA entity mapping, fetching, locking and persistence-context rules. Use when creating or changing entities, associations, or fixing lazy-loading, N+1, or locking issues.
---

# Hibernate (JPA)

Check Hibernate/Boot version and whether Flyway/Liquibase manages the schema.

## Entities
- Every entity: `@Id`, no-arg constructor (protected is fine), no `final` class.
- `equals`/`hashCode`: based on the business key or on the id handled null-safely; never include lazy associations. Do not use Lombok `@Data`/`@EqualsAndHashCode` on entities.
- `@Enumerated(EnumType.STRING)`, never `ORDINAL`.
- Explicit `@Column(nullable, length, unique)` that match the database constraints.
- Money `BigDecimal` with `precision`/`scale`; time as `Instant`/`LocalDateTime` per project convention.
- Optimistic locking: `@Version` on entities that are concurrently updated.

## Associations and fetching
- Associations `LAZY` (`@ManyToOne`/`@OneToOne` default to EAGER; set `fetch = LAZY`). Never eager collections.
- Own the relationship on the side with the foreign key; keep both sides in sync with a small method on the parent (`addItem`).
- `cascade`/`orphanRemoval` only for true aggregates (parent owns child lifecycle). Never `CascadeType.ALL` on `@ManyToOne`.
- Prefer `Set` for unordered `@ManyToMany`; avoid `@ManyToMany` if the link has attributes (model a join entity).

## N+1 and performance
- Detect: one query per row when iterating a collection or mapping to DTOs.
- Fix with `JOIN FETCH`, `@EntityGraph`, `@BatchSize`/`default_batch_fetch_size`, or a DTO projection. Do not fetch-join multiple bag collections (`MultipleBagFetchException`) or combine collection fetch join with pagination (in-memory paging).
- `GenerationType.IDENTITY` disables JDBC insert batching; use sequences when bulk inserts matter (and the database supports them).

## Persistence context
- Entities loaded in a transaction are managed: changes are flushed automatically; no `save()` needed for updates (but harmless).
- Lazy loading outside a transaction throws `LazyInitializationException`. Fix by fetching what is needed in the service/query, not by `FetchType.EAGER` or relying on open-in-view. Keep the project's `spring.jpa.open-in-view` setting unless asked.
- Bulk JPQL/native updates bypass the persistence context; clear/refresh afterwards.
- Do not return entities to the web layer; map to DTOs inside the transaction.

## Schema
- Never use `hibernate.ddl-auto=update/create` outside tests. Schema changes go through the project's migration tool and need developer approval.

## Avoid
- `FetchType.EAGER` as a fix, `@Transactional` on controllers, catching `PersistenceException` to hide errors, second-level cache without a requirement, entities used as API payloads.
