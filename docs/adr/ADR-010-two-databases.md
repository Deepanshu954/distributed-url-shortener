# ADR-010: Analytics has its own database

## Context

Counting clicks writes constantly; redirects must not feel it.

## Decision

- Links live on the shards, statistics in a separate PostgreSQL database, each with its own connection pool, transactions and migrations.

## Alternatives

- **Statistics on the shards**: every click would compete with redirects for the same database.

## Consequences

- No transaction covers a link and its statistics; events connect them ([ADR-008](ADR-008-link-events.md)).
