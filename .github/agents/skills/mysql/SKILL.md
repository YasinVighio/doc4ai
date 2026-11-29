---
name: mysql
description: MySQL (InnoDB) schema, index, query and JDBC rules, including differences from H2 test behaviour. Use when writing MySQL-specific SQL, migrations, or diagnosing MySQL behaviour.
---

# MySQL

Check the server version (5.7 / 8.x / MariaDB differ) and whether a migration tool owns the schema.

## Schema
- Engine InnoDB, charset `utf8mb4`, a modern collation (`utf8mb4_0900_ai_ci` on 8.x / `utf8mb4_unicode_ci`). Default collations are case-insensitive: unique/equality on text is case-insensitive.
- Money `DECIMAL(p,s)`. Booleans `TINYINT(1)`/`BOOLEAN`. Flexible data `JSON` only when the shape truly varies.
- Time: `DATETIME` for local/absolute values, `TIMESTAMP` is limited to year 2038 and time-zone converted. Store UTC; set `serverTimezone`/`connectionTimeZone` consistently.
- Primary keys `BIGINT AUTO_INCREMENT`. Index every foreign key column (InnoDB creates one if missing, but be explicit in migrations).
- Names `lower_snake_case`; avoid reserved words (`order`, `group`, `key`); use `orders`, `customer_group`.
- Keep `NOT NULL`, `UNIQUE`, `FOREIGN KEY`, `CHECK` (enforced from 8.0.16) constraints in the schema.

## Indexes and queries
- Composite index follows the leftmost-prefix rule: order columns by equality first, then range, then sort.
- Check plans with `EXPLAIN`/`EXPLAIN ANALYZE`; avoid functions on indexed columns in `WHERE` (`DATE(col)`), leading wildcards `LIKE '%x'`, implicit type conversions.
- Large `OFFSET` pagination is slow; use keyset pagination for big tables.
- `INSERT ... ON DUPLICATE KEY UPDATE` for upsert; `SELECT ... FOR UPDATE` for row locks (InnoDB may take gap locks under `REPEATABLE READ`).
- Default isolation is `REPEATABLE READ`. Deadlocks happen: keep transactions short and lock in a consistent order; retry only idempotent work.
- Ensure `sql_mode` strict (`STRICT_TRANS_TABLES`) so bad data fails instead of being truncated.

## Changing schema
- Via the migration tool only. Prefer additive, backward-compatible steps (add nullable column -> backfill -> constrain). `ALTER TABLE` on big tables can lock; note the risk to the developer.
- Never alter or drop data/schema without explicit approval.

## JDBC / Spring
- Driver `com.mysql.cj.jdbc.Driver`; URL options of note: `useSSL`/`sslMode`, `serverTimezone`, `rewriteBatchedStatements=true` for batch inserts, `characterEncoding=UTF-8`.
- Hibernate: MySQL has no sequences, so entities use `IDENTITY`, which disables JDBC insert batching. Plan bulk inserts accordingly.

## H2 vs MySQL in tests
- H2 `MODE=MySQL` is only approximate. Do not trust H2 for: collation/case sensitivity, `ON DUPLICATE KEY`, locking, JSON functions, date functions, index behaviour. Flag native MySQL SQL as not verified by H2 tests and suggest a real-database check.
