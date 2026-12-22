# ADR-005: Token buckets in Redis, matched on the decoded route

## Context

The API is public and has no accounts. One client must not be able to use it up.

## Decision

- One token bucket per client address and kind of request: 10 writes, 100 redirects and 300 reads per minute. A Lua script refills and takes in one atomic step, so all nodes share the limit.
- Requests are matched with the same path patterns as the controllers, on the **decoded** path. `HEAD` counts like `GET`.
- IPv6 clients are identified by their /64 network.
- If Redis is down, writes are refused (503) and redirects allowed, or both are counted per node with `RATELIMIT_LOCAL_FALLBACK=true`.

## Alternatives

- **Fixed windows**: twice the limit can pass around the edge of a window.
- **Sliding logs**: exact, but store every request.
- **Matching the raw URL** (used until December 2026): `/api/%6Cinks` reached the controller but not the limiter.

## Consequences

- Everyone behind one address (an office, a mobile network) shares a limit.
