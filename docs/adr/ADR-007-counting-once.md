# ADR-007: Exactly-once counting on top of at-least-once delivery

## Context

Kafka may deliver a message again after a crash.

## Decision

- Every event has an ID. The consumer inserts it into `raw_click_events` (`ON CONFLICT DO NOTHING`) and counts the click only if the row is new, in one transaction.
- Counters change with single `UPDATE … + 1` statements, never by reading, changing and saving a row.
- Event IDs older than 7 days are deleted; nothing is redelivered that late.

## Alternatives

- **Kafka transactions**: cover Kafka to Kafka, not Kafka to PostgreSQL.

## Consequences

- One extra insert per click.
