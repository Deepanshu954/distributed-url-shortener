# TinyScale — Distributed URL Shortener & Analytics Engine

[![CI](https://github.com/Deepanshu954/distributed-url-shortener/actions/workflows/ci.yml/badge.svg)](https://github.com/Deepanshu954/distributed-url-shortener/actions)
[![Deploy](https://github.com/Deepanshu954/distributed-url-shortener/actions/workflows/deploy.yml/badge.svg)](https://github.com/Deepanshu954/distributed-url-shortener/actions)
[![Live Demo](https://img.shields.io/badge/Demo-deepanshu954.me-blueviolet?logo=github)](https://deepanshu954.me/)
[![Release](https://img.shields.io/github/v/release/Deepanshu954/distributed-url-shortener?color=purple&logo=github)](https://github.com/Deepanshu954/distributed-url-shortener/releases/tag/v2.0.0)
[![Java](https://img.shields.io/badge/Java-17%2B%20%7C%2021%2B%20%7C%2025-orange?logo=openjdk)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.5-brightgreen?logo=springboot)](https://spring.io/projects/spring-boot)
[![React](https://img.shields.io/badge/React-19.2-blue?logo=react)](https://react.dev/)
[![TypeScript](https://img.shields.io/badge/TypeScript-6.0-blue?logo=typescript)](https://www.typescriptlang.org/)
[![Tests](https://img.shields.io/badge/Tests-267%20Backend%20%2B%2016%20Vitest%20Passed-emerald)](https://github.com/Deepanshu954/distributed-url-shortener)

**TinyScale** is an enterprise-grade, distributed URL shortening and real-time link analytics platform designed for extreme read throughput, high availability, and horizontal scalability. Built with a distributed systems architecture featuring **compact 40-bit Snowflake-style ID generation**, **readable 7-character Base58 codes**, **Murmur3 Consistent Hashing with virtual nodes**, **Anti-Stampede Cache-Aside with Redis mutex locks**, and an **asynchronous click telemetry pipeline**.

Zero friction: Runs **100% natively without Docker** for local development, deploys as a **13-container distributed cluster**, and offers **live GitHub Pages demo** and **GitHub Actions CI/CD**.

---

## ⚡ Key Architectural Features

1. **Compact Snowflake-style Distributed ID Generation**
   - 40-bit time-ordered unique IDs (`28 bits seconds | 4 bits node ID | 8 bits sequence`): ~8.5 years from a 2026 epoch, 16 nodes, 256 IDs/second per node (4,096/s cluster-wide), with zero database coordination.
   - Sized deliberately: the classic 64-bit layout (4,096 IDs per *millisecond* per node) would need 11-character codes; 40 bits fit in **7 Base58 characters** (2^40 ≈ 1.10 T < 58^7 ≈ 2.21 T). Widths are constants, so rebalancing for more scale is a one-line change.
   - Short codes: each ID goes through a keyed 4-round **Feistel permutation** over the 40-bit space, then fixed-width **Base58** (no look-alike `0 O I l`). A Feistel network is a bijection, so codes are **unique by construction** (no collisions, no retries, no "used IDs" table), and consecutive IDs give unrelated-looking codes (not enumerable).

2. **Murmur3 Consistent Hash Ring with 150 Virtual Nodes**
   - Measured on 100k keys: 50.6% / 49.4% across two shards; adding a third shard moves 30.4% of keys (ideal 1/3), all of them to the new shard.
   - Writes go to each shard's primary, reads to its streaming replica (one retry on the primary if the replica is unreachable), each shard behind its own circuit breaker.

3. **Stampede-Proof Cache-Aside Pattern**
   - Redis cache-aside for hot redirects; a cached redirect makes zero database queries.
   - Prevents cache stampedes (dogpiling) with an atomic `SET NX PX` lock; caches "not found" for 60 s against scanners.
   - Randomised TTL jitter ($\pm 10\%$) against synchronized expiry; write-through after create/update/delete so a lagging replica can't plant stale entries.

4. **Non-Blocking Asynchronous Click Analytics**
   - The redirect returns immediately; clicks are published as events and aggregated asynchronously.
   - Kafka (keyed by short code, 6 partitions) with an idempotent consumer: a dedup table on the event ID gives exactly-once *effect* over at-least-once delivery. Without Kafka, a bounded in-process pipeline feeds the same consumer.

5. **Token Bucket Distributed Rate Limiter**
   - Per-client token buckets in one atomic Redis Lua script (writes 10/min, redirects 100/min), with proxy-aware client-IP resolution, a circuit breaker, and an in-memory fallback (`RATELIMIT_LOCAL_FALLBACK=true`) when Redis is unreachable.

6. **Full-Featured Modern Web Dashboard**
   - React 19, TypeScript, Tailwind CSS, TanStack Query and Recharts; route-level code splitting keeps the first load small.
   - Client-side QR codes with PNG export, click counts and last referrer per link, editing and deletion with the link's manage token.
   - Retries with a "waking up" notice while the free API cold-starts.

7. **Data Lifecycle**
   - An hourly job purges links that expired more than a day ago and idempotency keys past their 24 h window, on every shard, with indexes on both timestamp columns (`V2` migration).

---

## 🚀 1-Click Zero-Docker Quick Start

You can boot the entire full-stack application (Backend + Frontend) in seconds with **zero Docker requirement**:

```bash
# Clone repository
git clone https://github.com/Deepanshu954/distributed-url-shortener.git
cd "distributed-url-shortener"

# Start the full stack with 1 command
./scripts/run-local.sh
```

- **Frontend Dashboard**: [http://localhost:5173](http://localhost:5173)
- **Backend REST API**: [http://localhost:8080](http://localhost:8080)
- **Swagger UI (Interactive Docs)**: [http://localhost:8080/swagger-ui/index.html](http://localhost:8080/swagger-ui/index.html)
- **OpenAPI 3.0 JSON**: [http://localhost:8080/v3/api-docs](http://localhost:8080/v3/api-docs)
- **Health Check**: [http://localhost:8080/actuator/health](http://localhost:8080/actuator/health)
- **Prometheus Metrics**: [http://localhost:8080/actuator/prometheus](http://localhost:8080/actuator/prometheus)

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
| **Website** | https://deepanshu954.me | GitHub Pages, built and deployed by [`deploy.yml`](.github/workflows/deploy.yml) on every push to `master` |
| **API** | https://tinyscale-api.onrender.com ([Swagger](https://tinyscale-api.onrender.com/swagger-ui/index.html)) | Render free web service (Docker, 512 MB), defined in [`render.yaml`](render.yaml) |
| **Cache + rate limiter** | Render free Key Value (Redis-compatible) | Same Blueprint; private network only |
| **Databases** | In-memory H2 (links shard + analytics) | Flyway migrations at startup; data resets on restart |
| **Analytics pipeline** | In-process async thread pool | Kafka is off on the free plan; same consumer code path |
| **Keep-alive** | [`keep-alive.yml`](.github/workflows/keep-alive.yml) | Pings the API every minute, 24/7 (each run lasts ~6 h; the next is always queued) |

The free layout runs one shard, so sharding and Kafka are switched off there (`SHARDING_ENABLED=false`, `KAFKA_ENABLED=false`); the full topology runs with Docker Compose. If the API is ever asleep, the website shows "waking up" and retries instead of failing.

---

## 📖 REST API Reference

Interactive docs: [Swagger UI](https://tinyscale-api.onrender.com/swagger-ui/index.html). Errors are JSON: `{"error": "..."}`.

### 1. Shorten a URL
```http
POST /api/links
Content-Type: application/json
Idempotency-Key: <optional, e.g. a UUID>

{
  "longUrl": "https://github.com/torvalds/linux",
  "customAlias": "torvalds-linux",
  "ttlSeconds": 86400
}
```
`customAlias`, `ttlSeconds` and `expiresAt` (ISO-8601) are optional.

**Response (201 Created; 200 OK when the same Idempotency-Key is replayed within 24 h):**
```json
{
  "shortCode": "torvalds-linux",
  "shortUrl": "https://tinyscale-api.onrender.com/torvalds-linux",
  "longUrl": "https://github.com/torvalds/linux",
  "expiresAt": "2026-12-21T12:00:00Z",
  "manageToken": "6f1c…"
}
```
Keep `manageToken`: it is returned only once (an idempotent replay omits it) and is required to update or delete the link. The server stores only its SHA-256 hash. The web app keeps each link's token in the browser that created it.
Errors: `400` invalid URL/alias, `409` alias taken, `429` rate limited (with `Retry-After`).

### 2. Follow a short URL (redirect)
```http
GET /{shortCode}
```
`302 Found` with `Location: <longUrl>`; `404` if unknown or expired. The click is recorded asynchronously.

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
  "lastReferrer": "https://news.ycombinator.com"
}
```

### 7. Recent links (all shards, off by default)
```http
GET /api/links?page=0&size=20
```
Spring `Page` JSON, newest first, merged across shards (`size` ≤ 100, at most 10,000 rows deep). It lists every user's links, so it answers `404` unless `PUBLIC_LISTING_ENABLED=true`.

### Operations
`/actuator/health` (with `/liveness` and `/readiness`) and `/actuator/info` are always exposed. Docker Compose also exposes `prometheus`, `metrics` and `circuitbreakers` for Prometheus. The public deployment sets `ACTUATOR_EXPOSURE=health,info`. Health component details are hidden unless `HEALTH_SHOW_DETAILS=always`.

---

## 🧪 Testing, Hardening & Concurrency Benchmarking
 
Both the backend and frontend have comprehensive test suites ensuring zero regressions and enterprise security:

### Backend Test Suite (JUnit 5 + Mockito + SpringBootTest)
```bash
mvn test
# Results: 267 Tests Run, 0 Failures, 0 Errors, 0 Skipped
mvn test -Pdocker-tests   # adds the Testcontainers suites (needs Docker)
mvn test -Pchaos-tests    # opt-in chaos suites; not part of the default build or CI
```

### Frontend Test Suite (Vitest + React Testing Library + MSW)
```bash
cd frontend && npm test -- --run
# Results: 16 Tests Run, 16 Passed
```

### Load Testing
```bash
# Turn the rate limiter off, otherwise it returns 429s by design
RATELIMIT_ENABLED=false docker compose -f docker/docker-compose.yml up -d --build

# Redirects at a constant arrival rate; reports p95 latency and the error rate
k6 run -e BASE_URL=http://localhost -e RATE=200 -e DURATION=5m -e LINKS=50 scripts/load-tests/k6-redirect.js

# Older end-to-end script: mints links, measures 302 latency (p50/p95/p99) and click aggregation
bash scripts/load-tests/benchmark.sh
```
No load-test results are published yet; the k6 thresholds (p95 < 250 ms, < 1% errors) are targets.

### Production Bundle Build
```bash
cd frontend && npm run build
# Result: Clean production bundle compiled in frontend/dist/
```

---

## 📂 Project Structure

```
distributed-url-shortener/
├── backend/                               # Spring Boot 3.3, Java 21
│   ├── src/main/java/io/portfolio/urlshortener/
│   │   ├── shortener/                     # Snowflake IDs, Feistel + Base58 codes, validation, service, REST, purge job
│   │   ├── sharding/                      # Consistent hash ring, shard router, routing DataSource
│   │   ├── cache/                         # Redis cache-aside with stampede lock and negative cache
│   │   ├── ratelimit/                     # Token buckets (Redis Lua + in-memory fallback), client-IP resolution
│   │   ├── events/                        # Kafka publisher and idempotent consumers
│   │   ├── analytics/                     # Click stats API and aggregation
│   │   ├── contracts/                     # Interfaces (ShardRouter, UrlCache, EventPublisher, RateLimiter) + defaults
│   │   ├── config/                        # Shard and analytics persistence units
│   │   └── common/                        # Security, CORS, filters (request id, instance), errors, OpenAPI
│   ├── src/main/resources/
│   │   ├── application.yml                # Config; defaults to single-node H2, no Redis/Kafka
│   │   ├── db/migration/                  # Flyway: shard (V1 links, V2 purge indexes) and analytics
│   │   └── lua/token_bucket.lua           # Atomic rate-limit script
│   └── Dockerfile                         # Multi-stage image; JVM flags via JAVA_OPTS
├── frontend/                              # React 19 + Vite + TypeScript SPA
│   └── src/{pages,components,hooks,lib,test}
├── docker/                                # Compose cluster: nginx, 2 apps, sharded Postgres + replicas,
│                                          # Redis, Kafka, Prometheus, Grafana; prod override with Caddy
├── scripts/
│   ├── run-local.sh                       # Run backend + frontend locally without Docker
│   ├── deploy/server-setup.sh             # Idempotent VM setup for the production cluster
│   ├── demo/                              # Scripted API walkthrough
│   └── load-tests/                        # Benchmark, JMeter plans, seed data
├── render.yaml                            # Free Render deployment (API + Key Value) as code
└── .github/workflows/                     # CI, Pages deploy, keep-alive
```

---

## 📜 License
Apache License 2.0. Developed for demonstration of distributed systems engineering and portfolio capstone presentation.
