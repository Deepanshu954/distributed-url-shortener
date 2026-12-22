# ADR-008: Link events keep statistics in step with links

## Context

Statistics are stored by short code, and an alias can be deleted and used again by someone else.

## Decision

- Creating and deleting a link publishes an event with the time it happened. "Created" clears counts left by an earlier link; "deleted" clears them and ignores clicks that arrive late.
- A click may overtake the "created" event (they use different topics): clicks later than the creation time are kept.

## Alternatives

- **Storing statistics by link ID**: the redirect knows only the code, because the cache maps code to URL.

## Consequences

- If both events are lost while Kafka is down, a reused alias can show old clicks.
