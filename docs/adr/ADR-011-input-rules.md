# ADR-011: What a destination and an alias may be

## Context

A public shortener is attractive for phishing and for redirect loops.

## Decision

- Destinations: `http` or `https`, at most 8,192 characters, on a public host. Not allowed: private, loopback and link-local addresses, user names in the URL (`https://google.com@evil.example`), and this service itself.
- Aliases: 4–30 characters from `[A-Za-z0-9_-]`, except paths that belong to the API or the web app, and names that would pass for a page of the site. A taken alias answers 409 without suggestions.
- With `SAFE_BROWSING_API_KEY` set, destinations are checked against Google Safe Browsing. If Google does not answer within a second, the link is allowed.

## Alternatives

- **Resolving host names**: the service never fetches the URL, so there is nothing to protect, and names can change afterwards.

## Consequences

- Without a Safe Browsing key nothing stops a link to a malicious public site.
