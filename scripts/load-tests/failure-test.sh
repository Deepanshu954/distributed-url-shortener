#!/usr/bin/env bash
# Breaks the Docker Compose stack piece by piece while redirects keep coming, and fails if any
# redirect does. Needs Docker; k6 runs in a container.
#
#   RATELIMIT_ENABLED=false docker compose -f docker/docker-compose.yml up -d --build
#   scripts/load-tests/failure-test.sh
#   RATELIMIT_ENABLED=false docker compose -f docker/docker-compose.yml up -d    # repair
set -euo pipefail
cd "$(dirname "$0")/../.."
compose() { docker compose -f docker/docker-compose.yml "$@" >/dev/null 2>&1; }

break_things() {
  sleep 8;  echo "  8 s: both database replicas stop"; compose stop -t 1 shard1-replica shard2-replica
  sleep 9;  echo "~18 s: Redis is killed";              compose kill redis
  sleep 9;  echo "~28 s: Kafka is killed";              compose kill kafka
  sleep 9;  echo "~38 s: one of two app nodes is killed"; compose kill app2
}
break_things &

docker run --rm --network host -v "$PWD/scripts/load-tests:/scripts:ro" grafana/k6 run --quiet \
  -e BASE_URL="${BASE_URL:-http://localhost}" -e WARMUP=3s -e RATE="${RATE:-300}" -e DURATION=46s \
  -e MAX_FAILED="${MAX_FAILED:-0.001}" -e MAX_P95_MS="${MAX_P95_MS:-1000}" /scripts/k6-redirect.js
wait
