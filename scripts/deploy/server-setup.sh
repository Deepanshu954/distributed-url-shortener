#!/usr/bin/env bash
# ==============================================================================
# TinyScale — one-shot production setup for a fresh Ubuntu VM (idempotent).
#
#   curl -fsSL https://raw.githubusercontent.com/Deepanshu954/distributed-url-shortener/master/scripts/deploy/server-setup.sh \
#     | sudo DOMAIN=example.me GRAFANA_ADMIN_PASSWORD='change-me' bash
#
# Before running: point DNS A records for DOMAIN and grafana.DOMAIN at this
# server, so Caddy can obtain HTTPS certificates. Re-run to deploy updates.
# ==============================================================================
set -euo pipefail

: "${DOMAIN:?DOMAIN is required (e.g. tinyscale.me)}"
: "${GRAFANA_ADMIN_PASSWORD:?GRAFANA_ADMIN_PASSWORD is required}"
REPO_URL="${REPO_URL:-https://github.com/Deepanshu954/distributed-url-shortener.git}"
BRANCH="${BRANCH:-master}"
APP_DIR="${APP_DIR:-/opt/tinyscale}"

if ! command -v docker >/dev/null 2>&1; then
  echo "Installing Docker..."
  curl -fsSL https://get.docker.com | sh
fi

# The full stack (2 JVMs, 5 Postgres, Kafka, Grafana) wants ~4 GB; add swap as headroom.
if [ ! -f /swapfile ]; then
  fallocate -l 2G /swapfile && chmod 600 /swapfile && mkswap /swapfile && swapon /swapfile
  echo '/swapfile none swap sw 0 0' >> /etc/fstab
fi

if [ -d "$APP_DIR/.git" ]; then
  git -C "$APP_DIR" fetch --depth 1 origin "$BRANCH"
  git -C "$APP_DIR" reset --hard "origin/$BRANCH"
else
  git clone --depth 1 --branch "$BRANCH" "$REPO_URL" "$APP_DIR"
fi

cd "$APP_DIR/docker"
umask 077
# Database passwords are generated once and kept: the data volumes were created with them.
saved() { [ -f .env ] && sed -n "s/^$1=//p" .env | head -n 1 || true; }
DB_PASSWORD="$(saved DB_PASSWORD)"
REPLICATION_PASSWORD="$(saved REPLICATION_PASSWORD)"
printf '%s=%s\n' \
  DOMAIN "$DOMAIN" \
  GRAFANA_ADMIN_PASSWORD "$GRAFANA_ADMIN_PASSWORD" \
  DB_PASSWORD "${DB_PASSWORD:-$(openssl rand -hex 24)}" \
  REPLICATION_PASSWORD "${REPLICATION_PASSWORD:-$(openssl rand -hex 24)}" > .env.new
mv .env.new .env

docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d --build --remove-orphans
docker image prune -f >/dev/null

echo "Deployed: https://$DOMAIN  (Grafana: https://grafana.$DOMAIN)"
