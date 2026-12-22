# ADR-004: Cache-aside; writers overwrite, readers only fill

## Context

Redirects outnumber new links by far, and a few links get most of them.

## Decision

- Redirects read Redis first. On a miss one request takes a 2-second lock, reads the database and fills the cache; the others wait up to 150 ms for it.
- **Writers overwrite** the entry after a create, edit or delete. **Readers fill only an empty one** (`SET NX`): the value they read may already be out of date.
- Entries live 24 h ± 10%, so they do not all expire together, but never longer than the link itself.
- Unknown codes are cached as "not found" for 60 s.
- If an edit cannot reach Redis, its code is remembered and the old entry deleted when Redis is back.

## Alternatives

- **Deleting the entry on a write**: the next redirect would read a replica that may not have the write yet, and cache the old value for a day.
- **Caching in the application**: every node would have to be told about every edit.

## Consequences

- If a node dies while Redis is down, the edits it still remembered are forgotten: those links can redirect to the old place for up to a day.
- The lock has no fencing token. It only saves duplicate reads, so a lost lock is harmless.
