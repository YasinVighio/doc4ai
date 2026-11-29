---
name: orm
description: ORM design principles independent of tool - aggregates, entity vs DTO, transaction boundaries, when to use SQL instead of ORM. Use when designing persistence models or deciding between entity access, projections and native SQL.
---

# ORM Design

## Model
- Model by business aggregate: a root entity owns its children and is saved/loaded as a unit. Other aggregates are referenced by id or lazy reference, not deep object graphs.
- Keep entities focused on invariants (state + rules that must always hold). Cross-aggregate workflows belong in services.
- Value objects (address, money range) as embeddables/records instead of loose columns when they carry meaning.
- Inheritance: avoid unless a real polymorphic model exists; prefer composition. If used, know the strategy trade-off (single table = fewer joins, nullable columns; joined = normalised, more joins).

## Entity vs DTO vs projection
- Write paths: load entity, apply the business rule, let the unit of work flush.
- Read/list/report paths: use DTO projections or purpose-built queries; do not load full entity graphs to display three columns.
- API/UI boundaries receive DTOs only. Mapping happens in the service/mapper layer inside the transaction.

## Unit of work and identity
- One persistence context per transaction: the same row loads to the same instance; changes are tracked and flushed on commit.
- Do not hold entities across transactions or threads. Re-load by id.
- Detached entity updates: load managed copy and copy changed fields; avoid blind `merge` of client data (overwrites unseen fields).

## Transactions and consistency
- Transaction per business operation, in the service layer. Keep reads and writes of one rule in the same transaction.
- Concurrent updates: optimistic locking by default; pessimistic locks only for hot spots with a measured reason; unique constraints as the final guard against duplicates.
- Database constraints (not null, unique, foreign key, check) are part of the model. Do not rely on application checks alone.

## When not to use the ORM
- Large reports, bulk updates/deletes, set-based logic, vendor features: use JPQL bulk, `@Query(nativeQuery = true)`, or `JdbcTemplate`. Keep SQL parameterised and covered by a test.
- Bulk operations skip lifecycle callbacks and the cache; clear the persistence context afterwards.

## Common pitfalls
- N+1 selects; loading everything eagerly; exposing entities through APIs; business logic spread across repositories; unbounded `findAll()`; hidden lazy loads in templates/serialisers; schema drift between mapping and migrations.

## Decision rule
- Simple, small, transactional read/write of one aggregate: entity + repository.
- Read-only, wide, or aggregated: projection/SQL.
- If unsure about a model or schema change, propose options and ask the developer before implementing.
