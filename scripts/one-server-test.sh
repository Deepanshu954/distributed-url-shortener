#!/usr/bin/env bash
# Starts the image the live demo runs, with its memory limit, and checks that one address has the
# web app, the API and the short links (ADR-013).
#   docker build -t one-server . && scripts/one-server-test.sh one-server
set -euo pipefail

image=${1:-one-server}
port=${PORT:-18080}
site="http://localhost:$port"
browser='Accept: text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8'

java_opts=$(sed -n 's/^ *value: \(-XX:.*\)$/\1/p' "$(dirname "$0")/../render.yaml")
container=$(docker run -d -m 512m -p "$port:8080" -e JAVA_OPTS="$java_opts" -e APP_BASE_URL=https://sho.rt "$image")
trap 'docker rm -f "$container" > /dev/null' EXIT

fail() {
  echo "FAILED: $1"
  docker logs --tail 40 "$container"
  exit 1
}

# check <what> <expected, a regular expression> <actual>
check() {
  [[ $3 =~ $2 ]] || fail "$1: expected $2, got: ${3:0:300}"
  echo "ok: $1"
}

for _ in $(seq 90); do
  curl -sf -o /dev/null "$site/actuator/health/readiness" && break
  sleep 1
done || true

page=$(curl -s "$site/")
check "the address opens the web app" '<title>TinyScale' "$page"
for file in $(grep -oE '/?assets/[^"]+' <<< "$page" | sort -u); do
  check "$file" '^200 max-age=31536000' "$(curl -s -o /dev/null -w '%{http_code} %header{cache-control}' "$site/${file#/}")"
done
check "robots.txt" 'Sitemap: https' "$(curl -s "$site/robots.txt")"

created=$(curl -s -X POST "$site/api/shorten" -H 'Content-Type: application/json' -d '{"longUrl":"https://example.com/one"}')
check "POST /api/shorten" '"shortUrl":"https://sho\.rt/[1-9A-HJ-NP-Za-km-z]{7}"' "$created"
code=$(sed -E 's/.*"shortCode":"([^"]+)".*/\1/' <<< "$created")
check "the short link redirects" '^302 https://example\.com/one$' "$(curl -s -o /dev/null -w '%{http_code} %{redirect_url}' "$site/$code")"
check "a dead link in a browser" 'There is no link here.*404$' "$(curl -s -w '%{http_code}' -H "$browser" "$site/nope1234" | tr '\n' ' ')"
check "a dead link for a program" '^\{"error":"not found"\}404$' "$(curl -s -w '%{http_code}' "$site/nope1234")"

echo "memory: $(docker stats --no-stream --format '{{.MemUsage}}' "$container")"
