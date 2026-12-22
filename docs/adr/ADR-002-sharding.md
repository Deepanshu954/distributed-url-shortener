# ADR-002: PostgreSQL shards on a consistent-hash ring, one breaker per database

## Context

Links must be spread over several databases, and a redirect must find the right one without a lookup.

## Decision

- The short code is hashed (Murmur3) onto a ring with 150 virtual nodes per shard. Writes go to the shard's primary, redirects to its replica.
- If the replica cannot be reached, the read runs once more on the primary.
- Every database has its **own** circuit breaker, and only database trouble counts as a failure ("not found" and "wrong token" do not).
- Reads that must see the latest write (idempotency, a link's details) use the primary.

## Alternatives

- **hash mod N**: adding a shard moves almost every key instead of about 1/N.
- **A directory table**: one more lookup on the hot path, and one more thing that can fail.
- **One breaker per shard** (used until December 2026): a dead replica fails every other call, which is enough to open the shared breaker and cut off the healthy primary.

## Consequences

- No query spans shards; listing all links asks every shard.
- There is no tool yet to move keys when a shard is added.
