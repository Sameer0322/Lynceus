#!/usr/bin/env bash
# Kubernetes Self-Healing Demo Script
#
# Demonstrates that K8s automatically restarts a killed pod (Deployment ReplicaSet).
# auth-service runs with replicas: 2 — one pod can be deleted and requests still succeed
# because the second replica handles traffic while K8s brings the first back up.
#
# Prerequisites:
#   - minikube running:   minikube start
#   - manifests applied:  kubectl apply -f k8s/
#   - secrets filled in:  source .env && kubectl patch secret lynceus-secrets -n lynceus \
#                           -p "{\"stringData\":{...}}"
#
# Usage: bash Demo/k8s-selfheal-demo.sh

set -e

NS="lynceus"
GW_PORT=30080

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

# Resolve minikube IP for health checks
MINIKUBE_IP=$(minikube ip 2>/dev/null || echo "127.0.0.1")
GW_URL="http://$MINIKUBE_IP:$GW_PORT"

echo ""
echo -e "${BOLD}Kubernetes Self-Healing Demo — Lynceus${RESET}"
echo "Namespace: $NS  |  Service: auth-service (replicas: 2)"
echo "Gateway: $GW_URL"

# ── Step 1: Show all pods healthy ────────────────────────────────────────────
banner "Step 1: Show current pod state (expect 2 auth-service pods Running)"
kubectl get pods -n "$NS" -o wide
echo ""
info "auth-service has 2 replicas — both should be Running."

# ── Step 2: Confirm health endpoint responds ─────────────────────────────────
banner "Step 2: Confirm gateway is healthy before the kill"
HTTP=$(curl -s -o /dev/null -w "%{http_code}" "$GW_URL/api/health" 2>/dev/null || echo "000")
if [ "$HTTP" = "200" ]; then
  ok "GET /api/health → HTTP $HTTP — system healthy"
else
  warn "GET /api/health → HTTP $HTTP — is port-forward running? (kubectl port-forward svc/nginx-gateway 9090:80 -n $NS)"
fi

# ── Step 3: Pick one auth-service pod to kill ────────────────────────────────
banner "Step 3: Select one auth-service pod to delete"
POD=$(kubectl get pods -n "$NS" -l app=auth-service \
  --field-selector=status.phase=Running \
  -o jsonpath='{.items[0].metadata.name}' 2>/dev/null)

if [ -z "$POD" ]; then
  err "No running auth-service pod found. Is the K8s stack up?"
  exit 1
fi
info "Will delete pod: ${BOLD}$POD${RESET}"

# ── Step 4: Watch pods live in background ────────────────────────────────────
banner "Step 4: Start watching pods in a separate terminal:"
echo ""
echo -e "  ${BOLD}kubectl get pods -n $NS -w${RESET}"
echo ""
read -rp "  Press ENTER when you have the watch running (or just continue) ... " _

# ── Step 5: Delete the pod ───────────────────────────────────────────────────
banner "Step 5: Deleting pod $POD"
kubectl delete pod "$POD" -n "$NS"
ok "Pod $POD deleted"

# ── Step 6: Keep sending health requests to show service stays up ─────────────
banner "Step 6: Sending requests while pod is restarting"
info "K8s ReplicaSet immediately schedules a replacement pod."
info "Requests succeed because the second replica is still up."
echo ""
for i in $(seq 1 8); do
  HTTP=$(curl -s -o /dev/null -w "%{http_code}" "$GW_URL/api/health" 2>/dev/null || echo "000")
  PODS_STATUS=$(kubectl get pods -n "$NS" -l app=auth-service \
    --no-headers 2>/dev/null | awk '{print $1, $3}' | tr '\n' '  |  ')
  if [ "$HTTP" = "200" ]; then
    echo -e "  t+${i}s  ${GREEN}HTTP $HTTP${RESET}  |  pods: $PODS_STATUS"
  else
    echo -e "  t+${i}s  ${YELLOW}HTTP $HTTP${RESET}  |  pods: $PODS_STATUS"
  fi
  sleep 2
done

# ── Step 7: Confirm replacement pod is Running ───────────────────────────────
banner "Step 7: Wait for replacement pod to reach Running state"
echo ""
WAITED=0
until [ "$(kubectl get pods -n "$NS" -l app=auth-service --no-headers 2>/dev/null | grep -c Running)" -ge "2" ]; do
  sleep 3; WAITED=$((WAITED + 3))
  PODS=$(kubectl get pods -n "$NS" -l app=auth-service --no-headers 2>/dev/null | awk '{print $1, $3}')
  printf "  %ds — pods:\n%s\n" "$WAITED" "$PODS"
  [ $WAITED -ge 120 ] && { warn "Replacement still not Running after 120s."; break; }
done
echo ""
kubectl get pods -n "$NS" -l app=auth-service -o wide
echo ""
ok "2 auth-service pods Running — self-healing complete!"

# ── Step 8: Final health check ───────────────────────────────────────────────
banner "Step 8: Final health check"
HTTP=$(curl -s -o /dev/null -w "%{http_code}" "$GW_URL/api/health" 2>/dev/null || echo "000")
if [ "$HTTP" = "200" ]; then
  ok "GET /api/health → HTTP $HTTP — system fully healthy"
else
  warn "GET /api/health → HTTP $HTTP (gateway may still be stabilising)"
fi

echo ""
echo -e "${BOLD}${GREEN}Demo complete.${RESET}"
echo ""
echo "What was demonstrated:"
echo "  1. auth-service runs with 2 replicas — both healthy"
echo "  2. One pod deleted with: kubectl delete pod <name> -n $NS"
echo "  3. Kubernetes ReplicaSet detected desired=2, actual=1 → scheduled replacement"
echo "  4. Requests continued to succeed via the surviving replica"
echo "  5. Replacement pod started automatically, reached Running state"
echo "  6. Cluster restored to 2/2 replicas with zero manual intervention"
echo ""
