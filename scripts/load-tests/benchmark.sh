#!/usr/bin/env bash
# ==============================================================================
# TinyScale High-Throughput Concurrent Benchmark & Stress Test
# Tests Snowflake generation, read throughput, p99 latency, and click aggregation
# ==============================================================================

set -eo pipefail

BASE_URL="${1:-http://localhost:8080}"
TOTAL_READS=200
CONCURRENCY=10

GREEN='\033[0;32m'
CYAN='\033[0;36m'
YELLOW='\033[1;33m'
RED='\033[0;31m'
NC='\033[0m'
BOLD='\033[1m'

echo -e "${CYAN}${BOLD}"
echo "=================================================================="
echo "    TinyScale High-Throughput Concurrency Benchmark"
echo "=================================================================="
echo -e "${NC}"

# Check health
echo -n "Checking backend health... "
if ! curl -s "$BASE_URL/actuator/health" | grep -q '"status":"UP"'; then
  echo -e "${RED}FAILED. Make sure backend is running on $BASE_URL${NC}"
  exit 1
fi
echo -e "${GREEN}UP${NC}"

# 1. Benchmark Write Throughput (Snowflake ID Generation)
echo -e "\n${YELLOW}[1/3] Benchmarking Concurrent Writes (Snowflake + Base62)...${NC}"
BENCH_START=$(python3 -c 'import time; print(time.time())')

SHORT_CODES=()
for i in {1..20}; do
  RES=$(curl -s -X POST "$BASE_URL/api/links" \
    -H "Content-Type: application/json" \
    -d "{\"longUrl\": \"https://github.com/torvalds/linux/commit/$i\"}")
  # `|| true`: a non-201 body (e.g. 429) has no shortCode, and grep's exit 1 must not kill the script.
  CODE=$(echo "$RES" | grep -o '"shortCode":"[^"]*' | cut -d'"' -f4 || true)
  if [ -n "$CODE" ]; then
    SHORT_CODES+=("$CODE")
  else
    FAILED_WRITES=$((${FAILED_WRITES:-0} + 1))
  fi
done

if [ "${FAILED_WRITES:-0}" -gt 0 ]; then
  echo -e "${YELLOW}! ${FAILED_WRITES} write(s) rejected (rate limiter active? run with RATELIMIT_ENABLED=false for benchmarks)${NC}"
fi
if [ ${#SHORT_CODES[@]} -eq 0 ]; then
  echo -e "${RED}No links created — aborting benchmark.${NC}"
  exit 1
fi

BENCH_END=$(python3 -c 'import time; print(time.time())')
WRITE_TIME=$(python3 -c "print(round($BENCH_END - $BENCH_START, 3))")
echo -e "${GREEN}✓ Successfully generated ${#SHORT_CODES[@]} distributed links in ${WRITE_TIME}s${NC}"

TARGET_CODE="${SHORT_CODES[0]}"
echo -e "  Selected benchmark target short code: ${BOLD}/$TARGET_CODE${NC}"

# 2. Benchmark Read Redirection Throughput (Cache & Latency)
echo -e "\n${YELLOW}[2/3] Dispatching $TOTAL_READS Concurrent Reads against /$TARGET_CODE (Concurrency: $CONCURRENCY)...${NC}"

READ_START=$(python3 -c 'import time; print(time.time())')

# Run concurrent curl requests using background jobs
python3 - <<EOF
import concurrent.futures
import os
import ssl
import time
import urllib.error
import urllib.request

url = "$BASE_URL/$TARGET_CODE"
total = $TOTAL_READS
concurrency = $CONCURRENCY

class NoRedirect(urllib.request.HTTPRedirectHandler):
    """Measure the shortener's own 302, not the destination site's response time."""
    def redirect_request(self, *args, **kwargs):
        return None

ctx = ssl.create_default_context(cafile=os.environ.get("CURL_CA_BUNDLE"))
opener = urllib.request.build_opener(NoRedirect, urllib.request.HTTPSHandler(context=ctx))

def fetch(_):
    start = time.time()
    try:
        opener.open(urllib.request.Request(url, headers={"User-Agent": "Benchmark/1.0"}), timeout=5)
        status = 200
    except urllib.error.HTTPError as e:
        status = e.code  # 302 surfaces here because redirects are not followed
    except Exception:
        status = None    # connection/TLS/timeout failure
    return status, (time.time() - start) * 1000

with concurrent.futures.ThreadPoolExecutor(max_workers=concurrency) as executor:
    results = list(executor.map(fetch, range(total)))

ok = sorted(ms for status, ms in results if status == 302)
limited = sum(1 for status, _ in results if status == 429)
failed = total - len(ok) - limited
print(f"  302 redirects: {len(ok)}  rate-limited (429): {limited}  failed: {failed}")
if not ok:
    raise SystemExit("No successful redirects — aborting.")
pct = lambda q: ok[min(len(ok) - 1, int(len(ok) * q))]
print(f"RESULTS:p50={pct(0.50):.2f}ms:p95={pct(0.95):.2f}ms:p99={pct(0.99):.2f}ms:avg={sum(ok)/len(ok):.2f}ms")
with open("/tmp/tinyscale_bench_ok", "w") as f:
    f.write(str(len(ok)))
EOF

# 3. Verify Telemetry & Asynchronous Aggregation
echo -e "\n${YELLOW}[3/3] Verifying Asynchronous Click Analytics Aggregation...${NC}"
sleep 3
STATS=$(curl -s "$BASE_URL/api/links/$TARGET_CODE/stats")
CLICKS=$(echo "$STATS" | grep -o '"clickCount":[0-9]*' | cut -d':' -f2)

echo -e "  Telemetry Payload: $STATS"
OK_READS=$(cat /tmp/tinyscale_bench_ok 2>/dev/null || echo 0)
echo -e "${GREEN}✓ Total Clicks Recorded: ${BOLD}${CLICKS:-0}${NC} (successful redirects: $OK_READS of $TOTAL_READS; aggregation is async and may lag)"

echo -e "\n${GREEN}${BOLD}=================================================================="
echo "    Benchmark Completed                                           "
echo "==================================================================${NC}"
