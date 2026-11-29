---
name: spring-data-jpa
description: Spring Data JPA repository, query, paging, projection and transaction rules. Use when creating or changing repositories and queries.
---

# Spring Data JPA

Check existing repositories first and copy their style.

## Repositories
- Extend the narrowest interface the project uses (`JpaRepository<Entity, Id>` typically). One repository per aggregate root.
- Persistence only; no business logic. Services call repositories.
- Do not expose repository methods that nobody uses.

## Query methods
- Derived queries for simple, short conditions: `findByStatusAndCustomerId`. If the name exceeds ~3 conditions or needs joins, use `@Query`.
- `@Query` with **named parameters** (`@Param("status")`). JPQL by default; native only with a reason (vendor feature, performance) and a test.
- Single result: return `Optional<T>`. Existence: `existsBy...`. Count: `countBy...`. No `findAll()` for large tables.
- Never concatenate input into a query string. Dynamic sorting only from a whitelist.

## Paging and sorting
- Use `Pageable`/`Sort`; cap page size. For `@Query` with joins/group by, supply `countQuery`.
- Do not combine collection `JOIN FETCH` with paging (in-memory pagination). Page ids first or use a projection.
- Large exports: stream/slice (`Slice`, keyset pagination) instead of loading everything.

## Projections
- Interface or record projections for read models. Class-based DTO projection via `select new ...` in JPQL when constructor mapping is clear.
- Prefer projections over full entities for lists and reports.

## Modifying queries
- `@Modifying` + `@Query` for bulk update/delete, with `clearAutomatically = true` (and `flushAutomatically` when pending changes matter), inside `@Transactional`.
- `deleteById`/`delete(entity)` load first; bulk delete is a deliberate choice, not a default.

## Fetching
- `@EntityGraph(attributePaths = {...})` or `JOIN FETCH` to avoid N+1 for the specific use case. Do not make associations eager for one query.
- `getReferenceById` when only a reference (foreign key) is needed.

## Transactions
- `@Transactional(readOnly = true)` on read services; write services use plain `@Transactional`. Repositories inherit transactions from the caller.
- Derived `deleteBy...` and `@Modifying` require a transaction.

## Auditing / locking
- Reuse existing auditing (`@CreatedDate`, `@LastModifiedBy`) if the project has it. `@Lock` only with a stated reason; prefer `@Version`.

## Testing
- `@DataJpaTest` with the `test` profile (H2). Test the query's business result, including empty and boundary data. Note vendor differences between H2 and MySQL/PostgreSQL for native queries.

## Avoid
- Giant method names, `@Query` strings for trivial lookups, unbounded results, logic in default methods, returning entities from reports, silent `save` of detached client data.
