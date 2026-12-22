# ADR-006: Clicks are events; a redirect never waits for them

## Context

Counting a click inside the redirect would add a database write to every one.

## Decision

- The redirect publishes an event and answers. Kafka carries it, keyed by short code; without Kafka a bounded queue inside the process does.
- Publishing waits at most 250 ms, and not at all while the circuit breaker is open.
- A message that is not valid, or still fails after 6 retries (about 25 seconds), goes to `<topic>.DLT` so the ones behind it can continue.

## Alternatives

- **Writing the count directly**: slower redirects, and one hot row per popular link.
- **An outbox table**: loses nothing, but needs a database write per click, which is what this avoids.

## Consequences

- Clicks made while Kafka is down are lost (and counted as lost). Links and redirects are never affected.
