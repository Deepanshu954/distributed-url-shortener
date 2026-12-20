# TinyScale — Distributed URL Shortener & Analytics Engine

[![CI](https://github.com/Deepanshu954/distributed-url-shortener/actions/workflows/ci.yml/badge.svg)](https://github.com/Deepanshu954/distributed-url-shortener/actions)
[![Deploy](https://github.com/Deepanshu954/distributed-url-shortener/actions/workflows/deploy.yml/badge.svg)](https://github.com/Deepanshu954/distributed-url-shortener/actions)
[![Live Demo](https://img.shields.io/badge/Demo-GitHub%20Pages-blueviolet?logo=github)](https://deepanshu954.github.io/distributed-url-shortener/)
[![Release](https://img.shields.io/github/v/release/Deepanshu954/distributed-url-shortener?color=purple&logo=github)](https://github.com/Deepanshu954/distributed-url-shortener/releases/tag/v2.0.0)
[![Java](https://img.shields.io/badge/Java-17%2B%20%7C%2021%2B%20%7C%2025-orange?logo=openjdk)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.5-brightgreen?logo=springboot)](https://spring.io/projects/spring-boot)
[![React](https://img.shields.io/badge/React-18.3-blue?logo=react)](https://react.dev/)
[![TypeScript](https://img.shields.io/badge/TypeScript-5.6-blue?logo=typescript)](https://www.typescriptlang.org/)
[![Tests](https://img.shields.io/badge/Tests-239%20Backend%20%2B%206%20Vitest%20Passed-emerald)](https://github.com/Deepanshu954/distributed-url-shortener)

**TinyScale** is an enterprise-grade, distributed URL shortening and real-time link analytics platform designed for extreme read throughput, high availability, and horizontal scalability. Built with a distributed systems architecture featuring **compact 40-bit Snowflake-style ID generation**, **Base62 compact encoding**, **Murmur3 Consistent Hashing with virtual nodes**, **Anti-Stampede Cache-Aside with Redis mutex locks**, and an **asynchronous click telemetry pipeline**.

Zero friction: Runs **100% natively without Docker** for local development, deploys as a **13-container distributed cluster**, and offers **live GitHub Pages demo** and **GitHub Actions CI/CD**.

---

## ⚡ Key Architectural Features

1. **Compact Snowflake-style Distributed ID Generation**
   - 40-bit time-ordered unique IDs (`28 bits seconds | 4 bits node ID | 8 bits sequence`): ~8.5 years from a 2026 epoch, 16 nodes, 256 IDs/second per node (4,096/s cluster-wide), with zero database coordination.
   - Sized deliberately: the classic 64-bit layout (4,096 IDs per *millisecond* per node) would need 11-character codes; 40 bits fit exactly in **7 Base62 characters** (2^40 < 62^7). Widths are constants, so rebalancing for more scale is a one-line change.
   - Short codes: each ID goes through a keyed 4-round **Feistel permutation** over the 40-bit space, then fixed-width Base62. A Feistel network is a bijection, so codes are **unique by construction** (no collisions, no retries), and consecutive IDs give unrelated-looking codes (not enumerable).

2. **Murmur3 Consistent Hash Ring with 150 Virtual Nodes**
   - Uniform key distribution across independent database shards with minimum data movement during rebalancing ($K/N$ rehash ratio).
   - Dynamically routes read/write traffic across sharded PostgreSQL databases or standalone instances.

3. **Stampede-Proof Cache-Aside Pattern**
   - Redis cache-aside for hot redirects.
   - Prevents cache stampedes (dogpiling) using atomic `SETNX` distributed mutex locking.
   - Mitigates mass cache expirations with randomised TTL jitter ($\pm 10\%$).

4. **Non-Blocking Asynchronous Click Analytics**
   - High-throughput click redirection ($O(1)$ response time) decoupled from heavy analytical writes.
   - Kafka event streaming with automatic fallback to bounded internal thread pools during network partition or zero-cost native mode.

5. **Token Bucket Distributed Rate Limiter**
   - Pure IP-based rate limiting implemented in atomic Redis Lua scripts, with a circuit breaker and an optional per-instance in-memory token-bucket fallback (`RATELIMIT_LOCAL_FALLBACK=true`) for when Redis is unreachable.

6. **Full-Featured Modern Web Dashboard**
   - Built with React 18, TypeScript, Tailwind CSS, Lucide Icons, and Recharts.
   - Real-time client-side QR code generator with 1-click PNG high-res export.
   - Interactive click metrics, daily referral timeline charts, and instant link editing.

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

**Single free-tier instance instead:** [![Deploy to Render](https://render.com/images/deploy-to-render-button.svg)](https://render.com/deploy?repo=https://github.com/Deepanshu954/distributed-url-shortener) — [`render.yaml`](render.yaml) deploys only the API to Render's free plan (no DB/Redis/Kafka; in-memory H2 with local rate limiting, so data resets when the instance sleeps).

**Keep-alive:** [`.github/workflows/keep-alive.yml`](.github/workflows/keep-alive.yml) pings the free Render API every 5 minutes so it doesn't sleep (best-effort GitHub schedule).

**Frontend on GitHub Pages:** set the repository variable `VITE_API_BASE_URL` to your API URL; the Pages workflow builds against it.

---

## ☁️ Zero-Cost ($0) Cloud Deployment

The entire architecture is designed to run completely free without any credit card:

| Service | Free Provider | Specs |
| :--- | :--- | :--- |
| **Frontend Web App** | [Vercel](https://vercel.com) / [GitHub Pages](https://pages.github.com) | Global Edge CDN, SSL, Unlimited |
| **Backend API** | [Render](https://render.com) / [Fly.io](https://fly.io) | Free Web Service (512MB RAM) |
| **Database** | [Neon.tech](https://neon.tech) | Serverless PostgreSQL (0.5 GB free) |
| **Distributed Cache** | [Upstash Redis](https://upstash.com) | Serverless Redis (10K ops/day free) |
| **Analytics Stream** | [Upstash Kafka](https://upstash.com) or Async Threadpool | Free Tier or Internal ThreadPool ($0) |

---

## 📖 REST API Reference

### 1. Shorten a URL
```http
POST /api/links
Content-Type: application/json
Idempotency-Key: <optional-uuid>

{
  "longUrl": "https://github.com/torvalds/linux",
  "customAlias": "torvalds-linux",
  "ttlSeconds": 86400
}
```

**Response (201 Created):**
```json
{
  "shortCode": "torvalds-linux",
  "longUrl": "https://github.com/torvalds/linux",
  "createdAt": "2026-09-07T12:00:00Z",
  "expiresAt": "2026-09-08T12:00:00Z"
}
```

### 2. Follow Short URL (Redirect)
```http
GET /{shortCode}
```
**Response:** `HTTP 302 Found` with `Location: <longUrl>`. Automatically increments asynchronous click analytics.

### 3. Retrieve Link Metadata
```http
GET /api/links/{shortCode}
```

### 4. Update Destination URL
```http
PUT /api/links/{shortCode}
Content-Type: application/json

{
  "newLongUrl": "https://kernel.org"
}
```
*(Automatically evicts cache across all tiers to eliminate stale redirects)*.

### 5. Delete Short Link
```http
DELETE /api/links/{shortCode}
```

### 6. Query Click Analytics
```http
GET /api/links/{shortCode}/stats
```
**Response (200 OK):**
```json
{
  "shortCode": "torvalds-linux",
  "clickCount": 1420,
  "lastClickedAt": "2026-09-07T15:20:10Z",
  "lastReferrer": "https://news.ycombinator.com"
}
```

---

## 🧪 Testing, Hardening & Concurrency Benchmarking
 
Both the backend and frontend have comprehensive test suites ensuring zero regressions and enterprise security:

### Backend Test Suite (JUnit 5 + Mockito + Testcontainers + SpringBootTest)
```bash
mvn test
# Results: 239 Tests Run, 0 Failures, 0 Errors, 0 Skipped (100% Passing)
```

### Frontend Test Suite (Vitest + React Testing Library + MSW)
```bash
cd frontend && npm test -- --run
# Results: 6 Tests Run, 6 Passed (100% Passing)
```

### High-Concurrency Benchmark
```bash
bash scripts/load-tests/benchmark.sh
# Results: Snowflake links minted, 302 redirect latency (p50/p95/p99) and click aggregation
# Run with RATELIMIT_ENABLED=false to measure raw throughput (otherwise the limiter returns 429s by design)
# Real-time async click telemetry aggregated seamlessly
```

### Production Bundle Build
```bash
cd frontend && npm run build
# Result: Clean production bundle compiled in frontend/dist/
```

---

## 📂 Project Structure

```
distributed-url-shortener/
├── backend/                               # Spring Boot 3 Java Backend
│   ├── src/main/java/io/portfolio/urlshortener/
│   │   ├── analytics/                     # Async click stream & aggregation
│   │   ├── cache/                         # Stampede-proof Cache-Aside (Redis)
│   │   ├── common/                        # SecurityConfig, CORS, GlobalExceptionHandler
│   │   ├── events/                        # Kafka event publisher & threadpool fallbacks
│   │   ├── ratelimit/                     # Token Bucket IP rate limiter
│   │   ├── sharding/                      # Snowflake generator & Consistent Hash Ring
│   │   └── shortener/                     # Link entity, service, and REST controllers
│   ├── src/main/resources/
│   │   ├── application.yml                # Config; defaults to native H2 / no-Redis mode
│   │   └── db/migration/                  # Flyway database schemas
│   ├── Dockerfile                         # Multi-stage backend container definition
│   └── pom.xml                            # Backend Maven POM
├── frontend/                              # Vite + React 18 Modern SPA
│   ├── src/
│   │   ├── components/                    # LinkTable, StatsChart, NavBar, UI primitives
│   │   ├── hooks/                         # TanStack Query hooks (use-links, use-stats)
│   │   ├── pages/                         # Landing, Dashboard, LinkDetail, Redirect
│   │   └── lib/                           # API client, Base62 validator, LocalStorage
│   ├── public/                            # Static web assets & icons
│   ├── package.json                       # Frontend dependencies & scripts
│   └── vite.config.ts                     # Vite build configuration
├── docker/                                # Multi-shard PostgreSQL, Redis, Kafka, Observability
│   ├── docker-compose.yml                 # Distributed cluster orchestration
│   ├── postgres/                          # Shard replication initialization
│   ├── prometheus/                        # Metrics scraping configuration
│   └── grafana/                           # Dashboards & alert provisioning
├── scripts/                               # Operational, testing & verification scripts
│   ├── run-local.sh                       # 1-Click native zero-docker runner
│   ├── demo/                              # Smoke test & live demonstration scripts (demo.sh)
│   └── load-tests/                        # Concurrency benchmarks and JMeter test suites
└── pom.xml                                # Root Maven aggregator POM
```

---

## 📜 License
Apache License 2.0. Developed for demonstration of distributed systems engineering and portfolio capstone presentation.
