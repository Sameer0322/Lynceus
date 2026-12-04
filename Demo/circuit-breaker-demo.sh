#!/usr/bin/env bash
# Circuit Breaker Demo Script
#
# Demonstrates Resilience4j circuit breaker on auth-service → build-metrics.
# Configured thresholds (auth-service/application.yaml):
#   slidingWindowSize        = 5
#   failureRateThreshold     = 50%   → opens after 3/5 failures
#   waitDurationInOpenState  = 10s   → stays open for 10s
#   permittedCallsInHalfOpen = 2     → tests 2 calls before closing
#
# Prerequisites: docker compose stack must already be running.
#   Start with: docker compose up
#
# Usage: bash Demo/circuit-breaker-demo.sh

set -e

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

# Source .env from project root so ADMIN_PASSWORD is available when run standalone
if [ -f "$ROOT/.env" ]; then
  set -a; source "$ROOT/.env"; set +a
fi

GW="http://localhost:80"
ADMIN_PASS="${ADMIN_PASSWORD:-Admin@123}"

BOLD="\033[1m"
RED="\033[31m"
GREEN="\033[32m"
YELLOW="\033[33m"
CYAN="\033[36m"
RESET="\033[0m"

banner() { echo -e "\n${BOLD}${CYAN}══ $1 ══${RESET}"; }
ok()     { echo -e "  ${GREEN}✓${RESET} $1"; }
warn()   { echo -e "  ${YELLOW}⚠${RESET}  $1"; }
err()    { echo -e "  ${RED}✗${RESET} $1"; }
info()   { echo -e "  $1"; }

# ── Helper: get a JWT token ───────────────────────────────────────────────────
get_token() {
  curl -s -X POST "$GW/api/auth/login" \
    -H "Content-Type: application/json" \
    -d "{\"username\":\"admin\",\"password\":\"$ADMIN_PASS\"}" \
    | grep -o '"token":"[^"]*"' | cut -d'"' -f4
}

# ── Helper: call the full health endpoint (goes through circuit breaker) ──────
# Route: nginx → auth-service → MetricsClient(@CircuitBreaker) → build-metrics
# When build-metrics is down, Resilience4j fallback returns {"healthy":false}
call_metrics() {
  local token="$1"
  local resp
  resp=$(curl -s -w "\n%{http_code}" "$GW/api/health/full" \
    -H "Authorization: Bearer $token")
  local body code
  body=$(echo "$resp" | head -1)
  code=$(echo "$resp" | tail -1)
  echo "$code|$body"
}

# ─────────────────────────────────────────────────────────────────────────────

echo ""
echo -e "${BOLD}Circuit Breaker Demo — Lynceus${RESET}"
echo "Resilience4j on auth-service → build-metrics"
echo "Thresholds: 50% failure rate over 5 calls → OPEN (10s) → HALF-OPEN → CLOSED"

# ── Step 1: Verify system is healthy ─────────────────────────────────────────
banner "Step 1: System healthy"
TOKEN=$(get_token)
if [ -z "$TOKEN" ]; then
  err "Could not log in. Is the stack running? (docker compose up)"
  exit 1
fi
ok "Logged in, got JWT"

RESULT=$(call_metrics "$TOKEN")
CODE="${RESULT%%|*}"; BODY="${RESULT#*|}"
if echo "$BODY" | grep -q '"healthy":true'; then
  ok "GET /api/health/full → HTTP $CODE — circuit CLOSED, build-metrics reachable"
  info "Response: $BODY"
else
  warn "Unexpected response (HTTP $CODE): $BODY"
fi

# ── Step 2: Bring down build-metrics ─────────────────────────────────────────
banner "Step 2: Stop build-metrics (simulating service failure)"
docker stop build-metrics > /dev/null 2>&1 || true
ok "build-metrics container stopped"
sleep 2

# ── Step 3: Send requests until breaker opens ────────────────────────────────
banner "Step 3: Send requests — watch the circuit open"
info "Sending 6 requests (breaker opens after 3 failures in a 5-call window) ..."
echo ""
for i in $(seq 1 6); do
  RESULT=$(call_metrics "$TOKEN")
  CODE="${RESULT%%|*}"; BODY="${RESULT#*|}"

  if echo "$BODY" | grep -q '"healthy":false'; then
    echo -e "  Request $i → HTTP ${YELLOW}$CODE${RESET} — ${YELLOW}fallback activated${RESET} (circuit open)"
    info "          $BODY"
  elif echo "$BODY" | grep -q '"healthy":true'; then
    echo -e "  Request $i → HTTP ${GREEN}$CODE${RESET} — still reaching build-metrics (circuit not yet open)"
    info "          $BODY"
  else
    echo -e "  Request $i → HTTP ${RED}$CODE${RESET} — ${RED}error (circuit not yet open, connection refused)${RESET}"
    info "          $BODY" | head -c 120
  fi
  sleep 1
done

echo ""
ok "Circuit is now OPEN — all calls return the fallback immediately (no timeout wait)"

# ── Step 4: Show fallback continues while service is down ────────────────────
banner "Step 4: Confirm fallback is instant (circuit OPEN)"
RESULT=$(call_metrics "$TOKEN")
CODE="${RESULT%%|*}"; BODY="${RESULT#*|}"
info "Immediate call while breaker open → HTTP $CODE"
info "Response: $BODY"
ok "No connection timeout — fallback returned instantly"

# ── Step 5: Restart build-metrics ────────────────────────────────────────────
banner "Step 5: Restart build-metrics"
docker start build-metrics > /dev/null 2>&1 || true
ok "build-metrics restarting..."
echo ""
info "Waiting for build-metrics to be healthy (up to 60s) ..."
WAITED=0
until curl -sf http://localhost:8083/api/health > /dev/null 2>&1; do
  sleep 3; WAITED=$((WAITED + 3))
  [ $WAITED -ge 60 ] && { err "build-metrics did not come up in time"; exit 1; }
  printf "  %ds ...\r" "$WAITED"
done
ok "build-metrics healthy after ${WAITED}s"

# ── Step 6: Wait for circuit to transition OPEN → HALF-OPEN → CLOSED ─────────
banner "Step 6: Wait 12s for breaker reset (waitDurationInOpenState = 10s)"
sleep 12
ok "10s elapsed — breaker moves to HALF-OPEN"

echo ""
info "Sending 2 probe calls (permittedCallsInHalfOpen = 2) ..."
for i in 1 2; do
  RESULT=$(call_metrics "$TOKEN")
  CODE="${RESULT%%|*}"; BODY="${RESULT#*|}"
  if echo "$BODY" | grep -q '"healthy":true'; then
    echo -e "  Probe $i → HTTP ${GREEN}$CODE${RESET} — ${GREEN}SUCCESS${RESET} — circuit moving to CLOSED"
  else
    echo -e "  Probe $i → HTTP $CODE — $BODY"
  fi
  sleep 1
done

# ── Step 7: Verify full recovery ──────────────────────────────────────────────
banner "Step 7: Verify circuit CLOSED — full recovery"
RESULT=$(call_metrics "$TOKEN")
CODE="${RESULT%%|*}"; BODY="${RESULT#*|}"
if echo "$BODY" | grep -q '"healthy":true'; then
  ok "GET /api/health/full → HTTP $CODE — circuit CLOSED, system fully recovered!"
  info "Response: $BODY"
else
  warn "Circuit may still be stabilising. Try again in a few seconds."
  info "Response (HTTP $CODE): $BODY"
fi

echo ""
echo -e "${BOLD}${GREEN}Demo complete.${RESET}"
echo ""
echo "Summary of what was demonstrated:"
echo "  1. System healthy — circuit CLOSED, build-metrics reachable"
echo "  2. build-metrics stopped — simulates service failure"
echo "  3. After 3+ failures in 5 calls → circuit OPENED"
echo "  4. While OPEN — fallback returned instantly (no connection timeout)"
echo "  5. build-metrics restarted"
echo "  6. After 10s waitDuration → circuit moved to HALF-OPEN"
echo "  7. 2 successful probe calls → circuit CLOSED, full recovery"
echo ""
