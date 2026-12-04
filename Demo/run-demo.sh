#!/usr/bin/env bash
# Run the full Lynceus stack locally using Docker Compose (microservices + nginx).
# Usage: bash Demo/run-demo.sh   (from project root)
#
# What it does:
#   1. Checks prerequisites (Docker, docker compose)
#   2. Builds and starts all services via docker-compose
#   3. Waits for the nginx gateway to be ready
#   4. Seeds dummy data
#   5. Starts the Vite frontend dev server (port 5173)
#   6. Opens the browser

set -e

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DEMO="$ROOT/Demo"
LOGS="$DEMO/logs"
mkdir -p "$LOGS"

echo "════════════════════════════════════════════════"
echo "  Lynceus — Local Demo (microservices)"
echo "  Project root: $ROOT"
echo "════════════════════════════════════════════════"

# ── 0. Check prerequisites ──────────────────────────────────────────────────
for cmd in docker node npm; do
  if ! command -v "$cmd" &>/dev/null; then
    echo "ERROR: '$cmd' not found. Please install it and re-run."
    exit 1
  fi
done
if ! docker compose version &>/dev/null 2>&1 && ! docker-compose version &>/dev/null 2>&1; then
  echo "ERROR: 'docker compose' (v2) or 'docker-compose' not found."
  exit 1
fi
if ! docker info &>/dev/null 2>&1; then
  echo "ERROR: Docker daemon is not running. Please start Docker Desktop and re-run."
  exit 1
fi
echo "✓ Prerequisites OK (docker, node, npm)"

# Detect compose command (v2 plugin vs standalone)
COMPOSE_CMD="docker compose"
if ! docker compose version &>/dev/null 2>&1; then
  COMPOSE_CMD="docker-compose"
fi

# ── 1. Write a demo .env if one does not exist ──────────────────────────────
ENV_FILE="$ROOT/.env"
if [ ! -f "$ENV_FILE" ]; then
  echo "→ Creating .env with demo values..."
  cat > "$ENV_FILE" <<'ENVEOF'
GITHUB_TOKEN=mock-token
GITHUB_TOKEN_SECONDARY=
JWT_SECRET=local-dev-secret-min-32-characters-ok!
ADMIN_USERNAME=admin
ADMIN_PASSWORD=Admin@123
ENVEOF
  echo "  ✓ .env created (edit before connecting a real GitHub org)"
else
  echo "  ✓ .env already present"
fi

# ── 2. Kill any leftover processes on frontend port ─────────────────────────
for PORT in 5173; do
  PID=$(lsof -ti tcp:"$PORT" 2>/dev/null || true)
  if [ -n "$PID" ]; then
    echo "⚠  Port $PORT in use (PID $PID) — killing..."
    kill -9 "$PID" 2>/dev/null || true
    sleep 0.5
  fi
done

# ── 3. Build & start all backend services via docker-compose ────────────────
echo ""
echo "→ Building and starting backend services (first run may take ~3-5 min)..."
echo "  log: Demo/logs/docker-compose.log"
(
  cd "$ROOT"
  $COMPOSE_CMD up --build -d
) > "$LOGS/docker-compose.log" 2>&1
echo "  ✓ docker-compose up complete"

# ── 4. Wait for nginx gateway ────────────────────────────────────────────────
echo ""
echo "→ Waiting for nginx gateway to be ready (up to 120s)..."
WAITED=0
until curl -s http://localhost:80/api/health > /dev/null 2>&1; do
  sleep 3
  WAITED=$((WAITED + 3))
  if [ $WAITED -ge 120 ]; then
    echo "ERROR: Gateway did not respond within 120s. Check Demo/logs/docker-compose.log"
    $COMPOSE_CMD -f "$ROOT/docker-compose.yml" logs --tail=30
    exit 1
  fi
  printf "  still waiting... ${WAITED}s\r"
done
echo "  ✓ Gateway ready after ${WAITED}s                   "

# ── 5. Start frontend ────────────────────────────────────────────────────────
echo ""
echo "→ Starting frontend dev server (port 5173)..."
(
  cd "$ROOT/frontend"
  [ ! -d node_modules ] && npm install --silent
  npm run dev > "$LOGS/frontend.log" 2>&1
) &
FRONTEND_PID=$!
echo "  PID $FRONTEND_PID  |  log: Demo/logs/frontend.log"

# Wait for frontend to be ready
sleep 4

# ── 6. Seed demo data ─────────────────────────────────────────────────────────
echo ""
bash "$DEMO/seed-demo-data.sh"

# ── 7. Open browser ───────────────────────────────────────────────────────────
sleep 1
echo ""
echo "→ Opening http://localhost:5173 ..."
open "http://localhost:5173" 2>/dev/null || xdg-open "http://localhost:5173" 2>/dev/null || true

echo ""
echo "════════════════════════════════════════════════"
echo "  All services running. Press Ctrl+C to stop."
echo "  Frontend  : http://localhost:5173"
echo "  Gateway   : http://localhost:80"
echo "  RabbitMQ  : http://localhost:15672  (guest/guest)"
echo "  Login     : admin / Admin@123"
echo "════════════════════════════════════════════════"
echo ""

# ── 8. Trap Ctrl+C to clean up ───────────────────────────────────────────────
cleanup() {
  echo ""
  echo "Stopping services..."
  kill "$FRONTEND_PID" 2>/dev/null || true
  (cd "$ROOT" && $COMPOSE_CMD down) 2>/dev/null || true
  echo "Done."
}
trap cleanup INT TERM

wait
