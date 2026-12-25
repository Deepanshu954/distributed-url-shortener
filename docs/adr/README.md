# Architecture decision records

Why the system is built the way it is. The code refers to these by number (`ADR-004`).

The numbers were already used in code comments, but the records themselves were missing; these were written
from the code in December 2026. Nothing refers to 003 and 009, so they are not here.

| | Decision |
|---|---|
| [001](ADR-001-ids-and-codes.md) | 40-bit Snowflake-style IDs, shown as 7 Base58 characters |
| [002](ADR-002-sharding.md) | PostgreSQL shards on a consistent-hash ring, one breaker per database |
| [004](ADR-004-caching.md) | Cache-aside; writers overwrite, readers only fill |
| [005](ADR-005-rate-limiting.md) | Token buckets in Redis, matched on the decoded route |
| [006](ADR-006-asynchronous-events.md) | Clicks are events; a redirect never waits for them |
| [007](ADR-007-counting-once.md) | Exactly-once counting on top of at-least-once delivery |
| [008](ADR-008-link-events.md) | Link events keep statistics in step with links |
| [010](ADR-010-two-databases.md) | Analytics has its own database |
| [011](ADR-011-input-rules.md) | What a destination and an alias may be |
| [012](ADR-012-idempotent-creation.md) | The idempotency key is reserved before the link is written |
| [013](ADR-013-one-address.md) | One address for the pages, the API and the short links |
