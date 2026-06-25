#!/usr/bin/env bash
set -euo pipefail

APP_DIR="${APP_DIR:-/opt/ai-super-agent}"
mkdir -p "$APP_DIR"

if [ ! -f "$APP_DIR/docker-compose.pgvector.yml" ]; then
  echo "Copy docker-compose.pgvector.yml to $APP_DIR first."
  exit 1
fi

if [ ! -f "$APP_DIR/.env" ]; then
  cat > "$APP_DIR/.env" <<'ENV'
POSTGRES_DB=ai_super_agent
POSTGRES_USER=ai_super_agent
POSTGRES_PASSWORD=change-this-password
POSTGRES_PORT=5432
ENV
  echo "Created $APP_DIR/.env. Edit POSTGRES_PASSWORD before starting."
  exit 1
fi

cd "$APP_DIR"
docker compose -f docker-compose.pgvector.yml up -d
docker compose -f docker-compose.pgvector.yml ps

