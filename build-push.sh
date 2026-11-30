#!/usr/bin/env bash
# Build all 4 services, create Docker images, and push to Docker Hub.
# Usage: ./build-push.sh [--push]
#
# Prerequisites:
#   - Docker Desktop running
#   - `docker login` already done as smriddhijain
#   - Maven 3.9+ and Java 21 on PATH

set -euo pipefail

PUSH=false
[[ "${1:-}" == "--push" ]] && PUSH=true

SERVICES=(pipeline-ingestion team-config build-metrics auth-service)
REGISTRY="smriddhijain"
TAG="1.0.0"

for svc in "${SERVICES[@]}"; do
  echo "==> Building $svc..."
  (cd "services/$svc" && mvn clean package -DskipTests -q)
  echo "==> Docker build $REGISTRY/$svc:$TAG"
  docker build -t "$REGISTRY/$svc:$TAG" "services/$svc"
done

if $PUSH; then
  for svc in "${SERVICES[@]}"; do
    echo "==> Pushing $REGISTRY/$svc:$TAG"
    docker push "$REGISTRY/$svc:$TAG"
  done
  echo "All images pushed."
else
  echo "Build complete. Run with --push to push images to Docker Hub."
fi
