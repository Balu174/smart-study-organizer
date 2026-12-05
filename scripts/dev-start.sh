#!/usr/bin/env bash
# Optional helper: starts PostgreSQL (Docker), the backend and the frontend together.
# Usage: bash scripts/dev-start.sh      Stop everything with Ctrl+C.
set -e
cd "$(dirname "$0")/.."
[ -f .env ] || { echo "Create .env first:  cp .env.example .env"; exit 1; }
if command -v docker >/dev/null 2>&1; then docker compose up -d postgres; fi
(cd backend && ./mvnw spring-boot:run) &
BACKEND=$!
trap 'kill $BACKEND 2>/dev/null' EXIT INT TERM
echo "Waiting for the backend on http://localhost:8080 ..."
for _ in $(seq 1 90); do curl -sf http://localhost:8080/actuator/health >/dev/null && break; sleep 2; done
cd frontend
[ -d node_modules ] || npm install
echo "Open http://localhost:5173 in your browser."
npm run dev
