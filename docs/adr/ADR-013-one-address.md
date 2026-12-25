# ADR-013: One address for the pages, the API and the short links

## Context

The web app was on a static host at `deepanshu954.me` and the API at `tinyscale-api.onrender.com`. So the short
links were long (34 characters instead of 23), and the good address could not be used for anything but pages: a
static host answers `POST /api/shorten` with 405 and cannot redirect.

## Decision

- One address has everything: `/` is the web app, `/api/**` the API, `/{code}` a short link. The image holds the
  server and the web app; `APP_WEB_DIR` switches the pages on.
- `POST /api/shorten` creates a link. `/api/links` is the older name of the same endpoint and stays.
- Short links always carry the configured address (`APP_BASE_URL`), whatever name the caller used.
- Page names are not available as aliases, nor are names that would pass for a page of the site (`login`, `resume`).
- A person who follows a dead link gets a page, a program gets JSON.

Docker Compose has had one address from the start, with nginx in front: it serves the pages and passes on the rest.

## Alternatives

- **A static host that passes the API and the links on to the server**: the pages would stay up while the server
  restarts, but each redirect takes a detour, and the rate limiter sees the host's address instead of the visitor's.
- **A subdomain for the links**: longer links, and the pages and the API still live apart.

## Consequences

- The web app and the API share an origin, so browsers send no CORS preflight requests.
- When the server is down, so are the pages.
- Strangers can create links under the site's own name. The check for malicious destinations
  ([ADR-011](ADR-011-input-rules.md)) matters more than before.
- A change to the web app redeploys the server.
