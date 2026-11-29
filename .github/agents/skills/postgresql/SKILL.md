---
name: postgresql
description: PostgreSQL schema, index, query and JDBC rules, including differences from H2 test behaviour. Use when writing PostgreSQL-specific SQL, migrations, or diagnosing PostgreSQL behaviour.
---

# PostgreSQL

Check the server version and whether a migration tool owns the schema.

## Schema
- Keys: `BIGINT GENERATED ALWAYS AS IDENTITY` (or sequences when Hibernate pooled optimisers are used; match `allocationSize` to the sequence increment). `uuid` type for UUIDs.
- Time: `timestamptz` for moments (stored UTC), `date` for dates. Avoid `timestamp` without zone for events.
- Text: `text` or `varchar(n)` (same performance); money `numeric(p,s)`; flags `boolean`.
- `jsonb` (not `json`) for flexible documents; index with GIN when queried. Arrays/ranges exist but reduce portability; use only with a reason.
- Unquoted identifiers fold to lower case; do not create quoted mixed-case names. Use `lower_snake_case`.
- Enums: prefer lookup tables or `CHECK` constraints over native enum types (easier to evolve).
- Keep `NOT NULL`, `UNIQUE`, `FOREIGN KEY`, `CHECK` constraints in the schema. Index foreign key columns yourself (PostgreSQL does not).

## Indexes and queries
- B-tree default; partial indexes (`WHERE active`) and expression indexes (`lower(email)`) for targeted lookups; `CREATE INDEX CONCURRENTLY` on live tables (cannot run inside a transaction block - check migration tool support).
- Inspect with `EXPLAIN (ANALYZE, BUFFERS)`. Avoid functions on indexed columns unless an expression index exists.
- Case-insensitive match: `lower(col) = lower(:x)` + expression index, or `citext`.
- Upsert: `INSERT ... ON CONFLICT (cols) DO UPDATE`. Queue-like work: `SELECT ... FOR UPDATE SKIP LOCKED`.
- Pagination: keyset for large tables; `OFFSET` degrades.
- Default isolation `READ COMMITTED`. `SERIALIZABLE` raises serialization failures that must be retried, only for idempotent work.
- Failed statements abort the whole transaction until rollback; do not catch-and-continue inside one transaction.

## Changing schema
- Via the migration tool only. Additive and backward-compatible steps. `ALTER TABLE` can take strong locks; warn the developer about large tables. Never alter or drop data/schema without approval.

## JDBC / Spring
- Driver `org.postgresql.Driver`. `reWriteBatchedInserts=true` helps batch inserts. Hibernate detects the dialect automatically; do not hardcode unless required.
- Sequences work with Hibernate batching (unlike IDENTITY).

## H2 vs PostgreSQL in tests
- H2 `MODE=PostgreSQL` is approximate. Do not trust H2 for: `jsonb`, arrays, `ON CONFLICT`, partial/expression indexes, `SKIP LOCKED`, case sensitivity, `timestamptz` handling, locking. Flag such SQL as not verified by H2 tests and suggest a real-database check.
