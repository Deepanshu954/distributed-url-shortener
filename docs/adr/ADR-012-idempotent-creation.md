# ADR-012: The idempotency key is reserved before the link is written

## Context

A client that gets no answer retries. That must not create a second link, even if both requests run at the same time. Key and link are usually on different shards, so no transaction covers both.

## Decision

1. INSERT the key with the code and ID of the link to be created. Only one request can win.
2. The winner writes the link. The others wait up to a second for it, then return it (200), or answer 409 with `Retry-After`.
3. If the winner died in between, the reservation has no link; after 10 seconds the next retry takes it over.

The key also stores a hash of the request: using it for a different request answers 422. Keys are free again after 24 hours.

## Alternatives

- **Writing the key after the link** (used until December 2026): ten parallel requests created five links.

## Consequences

- One extra write for requests that send a key.
- The manage token is returned only once; a replay cannot repeat it, because only its hash is stored.
