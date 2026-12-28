# TinyScale — Distributed URL Shortener & Analytics Engine

[![CI](https://github.com/Deepanshu954/distributed-url-shortener/actions/workflows/ci.yml/badge.svg)](https://github.com/Deepanshu954/distributed-url-shortener/actions)
[![Deploy](https://github.com/Deepanshu954/distributed-url-shortener/actions/workflows/deploy.yml/badge.svg)](https://github.com/Deepanshu954/distributed-url-shortener/actions)
[![Live Demo](https://img.shields.io/badge/Demo-deepanshu954.me-blueviolet?logo=github)](https://deepanshu954.me/)
[![Release](https://img.shields.io/github/v/release/Deepanshu954/distributed-url-shortener?color=purple&logo=github)](https://github.com/Deepanshu954/distributed-url-shortener/releases/tag/v2.0.0)
[![Java](https://img.shields.io/badge/Java-21-orange?logo=openjdk)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2-brightgreen?logo=springboot)](https://spring.io/projects/spring-boot)
[![React](https://img.shields.io/badge/React-19-blue?logo=react)](https://react.dev/)
[![TypeScript](https://img.shields.io/badge/TypeScript-6.0-blue?logo=typescript)](https://www.typescriptlang.org/)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue)](LICENSE)

**TinyScale** turns long URLs into 7-character links, redirects, and counts clicks per day. It is built as a small distributed
system: links are sharded over PostgreSQL databases, popular ones are answered from Redis, clicks travel through Kafka, and
redirects keep working when any one of these stops.

It runs three ways: on a laptop without installing a database, as a 13-container Docker Compose stack, and as a
[free live demo](https://deepanshu954.me).

---

## ⚡ How it works

1. **IDs without a central counter.** 40 bits: seconds since 2026, node number, sequence. That is 256 links per second and node, for up to 16 nodes, until mid-2034. A reversible (Feistel) permutation and Base58 turn each ID into a 7-character code: never a collision, and neighbours look unrelated. Nodes lease their number in Redis (`NODE_ID=auto`).
2. **Sharding by consistent hashing.** A Murmur3 ring with 150 virtual nodes per shard. Over 100,000 keys: 50.6% / 49.4% on two shards; a third shard moves 30.4% of the keys instead of nearly all. Writes go to a shard's primary, redirects to its replica, and to the primary if the replica is down.
3. **A cache that does not go stale.** Redirects read Redis first. Edits overwrite the entry; redirects only fill an empty one, so a slow reader cannot put an old destination back. One request reloads a missing key while the others wait. Unknown codes are remembered for 60 seconds.
4. **Clicks counted in the background, exactly once.** The redirect publishes an event and answers. The consumer remembers event IDs, so a redelivered message is not counted twice. Messages that cannot be processed go to a dead-letter topic.
5. **Limits per client.** Token buckets in one atomic Redis script: 10 writes, 100 redirects and 300 reads per minute.
6. **Safe retries.** With an `Idempotency-Key`, repeated and even simultaneous requests create one link.
7. **A circuit breaker per dependency,** so a broken one is skipped instead of waited for.

The reasons and the alternatives are in the [decision records](docs/adr/README.md).

### Measured

The whole stack and the load generator on **one 4-core machine** ([details](docs/load-test.md)):

| | |
|---|---|
| 1,000 redirects/s for 60 s | p50 1.9 ms, p95 7.3 ms, p99 16 ms, 0 failed; every click counted |
| 2,000 redirects/s | p95 63 ms, 0 failed |
| Limit of that machine | about 2,500 redirects/s |
| Both replicas, then Redis, then Kafka, then one app node killed at 300 redirects/s | **0 of 13,797 redirects failed** |

---

## 🚀 Quick start without Docker

Needs Java 17+ and Node.js 22:

```bash
# Clone repository
git clone https://github.com/Deepanshu954/distributed-url-shortener.git
cd distributed-url-shortener

./scripts/run-local.sh
```

- **Frontend Dashboard**: [http://localhost:5173](http://localhost:5173)
- **Backend REST API**: [http://localhost:8080](http://localhost:8080)
- **Swagger UI (Interactive Docs)**: [http://localhost:8080/swagger-ui/index.html](http://localhost:8080/swagger-ui/index.html)
- **OpenAPI 3.0 JSON**: [http://localhost:8080/v3/api-docs](http://localhost:8080/v3/api-docs)
- **Health Check**: [http://localhost:8080/actuator/health](http://localhost:8080/actuator/health)
- **Prometheus Metrics**: [http://localhost:8080/actuator/prometheus](http://localhost:8080/actuator/prometheus)

### The whole system with Docker

```bash
docker compose -f docker/docker-compose.yml up -d --build
```

Web app http://localhost:5173, API http://localhost, Prometheus http://localhost:9090 (with alerts), Grafana http://localhost:3000.
Settings: [`.env.example`](.env.example).

---

## 🌐 Production Deployment (full cluster, one VM)

Runs the complete stack — nginx load balancer, 2 app nodes, 2 sharded Postgres primaries + replicas, analytics DB, Redis, Kafka, Prometheus, Grafana — on a single VM behind [Caddy](https://caddyserver.com) with automatic HTTPS. Only ports 80/443 are public.

1. Create an Ubuntu VM with **4 GB RAM** (e.g. a DigitalOcean droplet) and point DNS `A` records for `yourdomain` and `grafana.yourdomain` at it.
2. On the VM:
   ```bash
   curl -fsSL https://raw.githubusercontent.com/Deepanshu954/distributed-url-shortener/master/scripts/deploy/server-setup.sh \
     | sudo DOMAIN=yourdomain GRAFANA_ADMIN_PASSWORD='choose-one' bash
   ```
   Re-run the same command to deploy updates. Config: [`docker/docker-compose.prod.yml`](docker/docker-compose.prod.yml), [`docker/caddy/Caddyfile`](docker/caddy/Caddyfile).

**Single free-tier instance instead:** [![Deploy to Render](https://render.com/images/deploy-to-render-button.svg)](https://render.com/deploy?repo=https://github.com/Deepanshu954/distributed-url-shortener) — see the live demo section below.

---

## ☁️ Live Demo — $0, no credit card

| Part | Where | How |
| :--- | :--- | :--- |
| **Web app, API and short links** | https://tinyscale-api.onrender.com ([Swagger](https://tinyscale-api.onrender.com/swagger-ui/index.html)) | One free Render web service (Docker, 512 MB) with the web app inside, defined in [`render.yaml`](render.yaml) ([ADR-013](docs/adr/ADR-013-one-address.md)) |
| **Domain** | https://deepanshu954.me | Short links carry it. While its DNS points at GitHub Pages, that copy of the web app ([`deploy.yml`](.github/workflows/deploy.yml)) forwards short links to the server; `POST /api/shorten` needs the DNS to point at Render |
| **Cache + rate limiter** | Render free Key Value (Redis-compatible) | Same Blueprint; private network only |
| **Databases** | [Neon](https://neon.com) free PostgreSQL 16 (links + analytics) | Same region as the API; links survive restarts. Sleeps when unused, so the app closes idle connections (`DB_RELEASE_WHEN_IDLE`) |
| **Analytics pipeline** | In-process async thread pool | Kafka is off on the free plan; same consumer code path |
| **Keep-alive** | [`keep-alive.yml`](.github/workflows/keep-alive.yml) | Pings the API every minute; each run lasts ~6 h and starts the next one |

The free layout runs one shard, so sharding and Kafka are switched off there (`SHARDING_ENABLED=false`, `KAFKA_ENABLED=false`); the full topology runs with Docker Compose. If the API is ever asleep, the website shows "waking up" and retries instead of failing.

---

## 📖 REST API Reference

Interactive docs: [Swagger UI](https://tinyscale-api.onrender.com/swagger-ui/index.html). Errors are JSON: `{"error": "..."}`.

### 1. Shorten a URL
```http
POST /api/shorten
Content-Type: application/json
Idempotency-Key: <optional, e.g. a UUID>

{
  "longUrl": "https://github.com/torvalds/linux",
  "customAlias": "torvalds-linux",
  "ttlSeconds": 86400
}
```
`customAlias`, `ttlSeconds` and `expiresAt` (ISO-8601) are optional. `POST /api/links` is the older name of the same endpoint.

**Response (201 Created; 200 OK when the same Idempotency-Key is replayed within 24 h):**
```json
{
  "shortCode": "torvalds-linux",
  "shortUrl": "https://deepanshu954.me/torvalds-linux",
  "longUrl": "https://github.com/torvalds/linux",
  "expiresAt": "2026-12-21T12:00:00Z",
  "manageToken": "6f1c…"
}
```
Keep `manageToken`: it is returned only once (an idempotent replay omits it) and is required to update or delete the link. The server stores only its SHA-256 hash. The web app keeps each link's token in the browser that created it.
Errors: `400` invalid URL, alias or expiry (at most 10 years); `409` alias taken, or a request with this Idempotency-Key is still running (`Retry-After`); `422` Idempotency-Key used before for a different request; `429` rate limited (`Retry-After`).

Destinations must be public `http(s)` addresses and may not point back to this service. With `SAFE_BROWSING_API_KEY` set, they are checked against Google Safe Browsing (off by default, because it sends every new destination to Google).

### 2. Follow a short URL (redirect)
```http
GET /{shortCode}
```
`302 Found` with `Location: <longUrl>`; `404` if unknown or expired. The click is recorded asynchronously; `HEAD` is answered the same way but not counted.

### 3. Link metadata
```http
GET /api/links/{shortCode}
```

### 4. Update destination or expiry
```http
PUT /api/links/{shortCode}
X-Manage-Token: <manageToken>
Content-Type: application/json

{ "longUrl": "https://kernel.org" }
```
`403` with a wrong token. The cache is updated in the same request, so the next redirect uses the new destination.

### 5. Delete a link
```http
DELETE /api/links/{shortCode}
X-Manage-Token: <manageToken>
```
`204 No Content`; the code answers `404` from then on.

### 6. Click analytics
```http
GET /api/links/{shortCode}/stats
```
```json
{
  "shortCode": "torvalds-linux",
  "clickCount": 1420,
  "lastClickAt": "2026-12-20T15:20:10Z",
  "lastReferrer": "https://news.ycombinator.com",
  "daily": [{ "day": "2026-12-19", "clicks": 1203 }, { "day": "2026-12-20", "clicks": 217 }]
}
```
`daily`: UTC days with clicks in the last 30 days.

### 7. Recent links (all shards, off by default)
```http
GET /api/links?page=0&size=20
```
Spring `Page` JSON, newest first, merged across shards (`size` ≤ 100, at most 10,000 rows deep). It lists every user's links, so it answers `404` unless `PUBLIC_LISTING_ENABLED=true`.

### Operations
`/actuator/health` (with `/liveness` and `/readiness`) and `/actuator/info` are always exposed. Docker Compose also exposes `prometheus`, `metrics` and `circuitbreakers` for Prometheus. The public deployment sets `ACTUATOR_EXPOSURE=health,info`. Health component details are hidden unless `HEALTH_SHOW_DETAILS=always`.

---

## 🧪 Tests

```bash
cd backend && mvn test                    # needs nothing installed; starts its own Kafka
cd backend && mvn test -Pdocker-tests     # the same code on real PostgreSQL shards, Redis and Kafka (Docker)
cd frontend && npm test && npm run lint
```

Both run on every pull request, together with CodeQL and checks of the Compose, nginx and Prometheus files. The web app is
deployed only from commits that passed.

```bash
# Load: redirects at a constant rate, and redirects while parts of the stack are killed
RATELIMIT_ENABLED=false docker compose -f docker/docker-compose.yml up -d --build
docker run --rm --network host -v "$PWD/scripts/load-tests:/s:ro" grafana/k6 run -e RATE=1000 -e DURATION=60s /s/k6-redirect.js
scripts/load-tests/failure-test.sh
```

---

## 📂 Project Structure

```
distributed-url-shortener/
├── backend/                               # Spring Boot 4.2, Java 21
│   ├── src/main/java/io/portfolio/urlshortener/
│   │   ├── shortener/                     # IDs, codes, validation, creating/following/managing links, REST, purge job
│   │   ├── sharding/                      # Consistent hash ring, shard router, routing DataSource
│   │   ├── cache/                         # Redis cache-aside with stampede lock and negative cache
│   │   ├── ratelimit/                     # Token buckets (Redis Lua + in-memory fallback), client-IP resolution
│   │   ├── events/                        # Kafka publisher and idempotent consumers
│   │   ├── analytics/                     # Click stats API and aggregation
│   │   ├── contracts/                     # Interfaces (ShardRouter, UrlCache, EventPublisher, RateLimiter) + defaults
│   │   ├── config/                        # Shard and analytics persistence units, serving the web app
│   │   └── common/                        # Security, CORS, filters (request id, instance), errors, OpenAPI
│   ├── src/main/resources/
│   │   ├── application.yml                # Config; defaults to single-node H2, no Redis/Kafka
│   │   ├── db/migration/                  # Flyway: shard and analytics migrations
│   │   └── lua/token_bucket.lua           # Atomic rate-limit script
├── frontend/                              # React 19 + Vite + TypeScript SPA
│   └── src/{pages,components,hooks,lib,test}
├── docker/                                # Compose cluster: nginx, 2 apps, sharded Postgres + replicas,
│                                          # Redis, Kafka, Prometheus, Grafana; prod override with Caddy
├── scripts/
│   ├── run-local.sh                       # Run backend + frontend locally without Docker
│   ├── deploy/server-setup.sh             # Idempotent VM setup for the production cluster
│   ├── demo/                              # Scripted API walkthrough
│   └── load-tests/                        # k6 load test and failure test
├── docs/                                  # Decision records, load and failure test results
├── Dockerfile                             # The server alone (Compose), or with the web app inside (live demo)
├── render.yaml                            # Free Render deployment (API + Key Value) as code
└── .github/workflows/                     # CI, Pages deploy, CodeQL, load test, keep-alive
```

---

## 📜 License

[Apache License 2.0](LICENSE)
