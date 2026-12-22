# Load test and failure test

Recorded on 22 December 2026. Repeat them with the commands below; the CI workflow
*Load test* (Actions → Load test → Run workflow) runs both on a fresh GitHub machine.

**Setup.** The whole Docker Compose stack (13 containers: nginx, 2 app nodes, 2 PostgreSQL shards with a
replica each, analytics PostgreSQL, Redis, Kafka, Prometheus, Grafana, web app) **and the load generator**
on one virtual machine with 4 vCPUs (Intel Xeon) and 16 GB RAM. App nodes: `-Xmx512m`, 768 MB limit.
Rate limiting off. 50 links, picked at random, so nearly every redirect is a cache hit.

## Redirects at a constant rate

| Rate asked for | Duration | Answered | Failed | p50 | p95 | p99 |
|---:|---:|---:|---:|---:|---:|---:|
| 500/s | 15 s | 500/s | 0 | 3.9 ms | 15.8 ms | 33 ms |
| **1,000/s** | **60 s** | **1,000/s** | **0 of 60,001** | **1.9 ms** | **7.3 ms** | **16 ms** |
| 2,000/s | 15 s | ~1,990/s | 0 | 18 ms | 63 ms | 108 ms |
| 5,000/s | 15 s | ~2,570/s | 0 | 115 ms | 553 ms | 1.2 s |

A JVM needs time to warm up: 500/s came first, on freshly started nodes, and is slower than 1,000/s. A later
22-second run at 1,000/s right after a restart had a p95 of 31 ms instead of 7.3 ms.

The machine is full at roughly 2,500 redirects per second. During a run at that limit the two app nodes used about
2.2 of the 4 cores, the load generator 0.5, and nginx and Kafka 0.2 each; Redis was idle (3%). More would need more
machines; this test says nothing about how well that scales.

**No click was lost:** after the 1,000/s run, the statistics added up to exactly the 63,752 redirects sent
(warm-up included).

```bash
RATELIMIT_ENABLED=false docker compose -f docker/docker-compose.yml up -d --build
docker run --rm --network host -v "$PWD/scripts/load-tests:/s:ro" grafana/k6 run \
  -e RATE=1000 -e DURATION=60s -e WARMUP=15s /s/k6-redirect.js
```

## Redirects while parts of the system die

300 redirects per second for 46 seconds. Nothing is repaired in between.

| Time | What happens | Redirects failed | p50 | p95 |
|---:|---|---:|---:|---:|
| 0–8 s | everything works | 0 | 2 ms | 7 ms |
| 8 s | both database replicas stop | 0 | 1 ms | 4 ms |
| 18 s | Redis is killed | 0 | 9 ms | 1.7 s for 4 s, then 7–18 ms |
| 28 s | Kafka is killed | 0 | 2 ms | 3 ms |
| 38 s | one of the two app nodes is killed | 0 | 1 ms | 2 ms |

**0 of 13,797 redirects failed**, with only one app node and the two primary databases left at the end. The slow
seconds are requests waiting for a timeout until the circuit breaker opens. Clicks made while Kafka was down
were not counted; that is the trade-off [ADR-006](adr/ADR-006-asynchronous-events.md) makes.

```bash
scripts/load-tests/failure-test.sh
```

## The same on a GitHub machine

[Run 50983507923](https://github.com/Deepanshu954/distributed-url-shortener/actions/runs/50983507923) of the *Load test* workflow (4 cores):

| Test | Failed | p50 | p95 | p99 |
|---|---:|---:|---:|---:|
| 500/s for 60 s | 0 of 30,001 | 2.3 ms | 7.8 ms | 17 ms |
| 300/s while parts die | 0 of 13,766 | 1.0 ms | 5.8 ms | 1.2 s |

Everything above ran on Spring Boot 3.3.5. After the upgrade to 4.2.1,
[run 51085427977](https://github.com/Deepanshu954/distributed-url-shortener/actions/runs/51085427977):

| Test | Failed | p50 | p95 | p99 |
|---|---:|---:|---:|---:|
| 500/s for 60 s | 0 of 30,001 | 1.3 ms | 4.2 ms | 7.7 ms |
| 300/s while parts die | 0 of 13,565 | 1.1 ms | 7.4 ms | 1.3 s |

Single runs on shared machines: they show that nothing broke, not that one version is faster.
