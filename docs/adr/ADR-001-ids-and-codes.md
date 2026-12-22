# ADR-001: 40-bit Snowflake-style IDs, shown as 7 Base58 characters

## Context

Several nodes create links at the same time. Codes must be unique without asking a central counter, short, and not guessable from one another.

## Decision

- An ID is 28 bits of seconds since 2026-01-01, 4 bits of node number and 8 bits of sequence: 256 links per second and node, 16 nodes.
- The ID goes through a 4-round Feistel permutation and becomes 7 Base58 characters. Both steps are reversible, so different IDs always give different codes.
- `NODE_ID=auto` leases a free node number in Redis. If two nodes share one anyway, the second INSERT fails on the primary key and that link gets another ID.
- If the clock jumps back by more than a second, the node refuses to create links (503) until it catches up.

## Alternatives

- **Auto-increment**: a central bottleneck, and codes that can be counted through.
- **Random codes**: need a lookup and retry for every new link, more often as the space fills.
- **Hash of the URL**: collides, and two people shortening one URL would share a link.
- **64-bit Snowflake**: needs 11 characters.

## Consequences

- IDs run out in mid-2034; the epoch or the widths must change before that.
- The permutation hides the order but is not encryption: its keys are in the source.
