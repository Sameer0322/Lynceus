# Lynceus — Operations Manual

Step-by-step guide for running, configuring, and deploying the microservices application.

---

## Table of contents

1. [Prerequisites](#1-prerequisites)
2. [Local development — Docker Compose](#2-local-development--docker-compose)
3. [Local development — manual startup](#3-local-development--manual-startup)
4. [GitHub PAT — required scopes](#4-github-pat--required-scopes)
5. [Kubernetes deployment](#5-kubernetes-deployment)
6. [First login and user management](#6-first-login-and-user-management)
7. [Circuit breaker — configuration and behaviour](#7-circuit-breaker--configuration-and-behaviour)
8. [Environment variable reference](#8-environment-variable-reference)

---

## 1. Prerequisites

| Tool | Version | Notes |
|---|---|---|
| Docker | 24+ | Required for Compose and building images |
| Docker Compose | v2 | Included with Docker Desktop |
| Java | 21+ | Only needed for manual startup |
| Maven | 3.9+ | Only needed for manual startup |
| Node.js | 18+ | For the React frontend |
| kubectl | any | Only needed for Kubernetes deployment |

---

## 2. Local development — Docker Compose

This is the fastest way to bring up all four services, RabbitMQ, and the NGINX gateway in one command.

```bash
git clone https://github.com/your-fork/Lynceus.git
cd Lynceus

cp .env.example .env
# Open .env and fill in the three required values (see below)

docker compose up --build
```

**Required `.env` values:**

```env
GITHUB_TOKEN=ghp_yourTokenHere
JWT_SECRET=a-random-string-at-least-32-characters-long
ADMIN_PASSWORD=YourAdminPassword
```

**Optional `.env` values:**

```env
GITHUB_TOKEN_SECONDARY=ghp_fallbackTokenHere   # second PAT for rate-limit failover
ADMIN_USERNAME=admin                             # default: admin
```

**What starts:**

| Container | Port (host) | Description |
|---|---|---|
| `lynceus-gateway` | `:80` | NGINX — single entry point for all API traffic |
| `pipeline-ingestion` | `:8081` | Fetches GitHub Actions runs, publishes to RabbitMQ |
| `team-config` | `:8082` | Manages teams and repo memberships |
| `build-metrics` | `:8083` | Consumes run events, stores aggregated metrics |
| `auth-service` | `:8084` | Login, JWT, user management |
| `lynceus-rabbitmq` | `:5672` / `:15672` | Message broker; management UI at `:15672` |

All API requests go through the gateway at `http://localhost:80`.

**Start the frontend separately:**

```bash
cd frontend
cp .env.example .env.local
# VITE_API_BASE defaults to http://localhost:80 — no edits needed
npm install
npm run dev   # opens at http://localhost:5173
```

---

## 3. Local development — manual startup

Use this if you need to run individual services outside Docker (e.g. for debugging with hot-reload).

You still need RabbitMQ running. The easiest way:

```bash
docker run -d --name rabbitmq \
  -p 5672:5672 -p 15672:15672 \
  rabbitmq:3.13-management-alpine
```

Build all services from the backend root:

```bash
cd backend
mvn clean package -DskipTests
```

Then start each service in its own terminal:

**Terminal 1 — pipeline-ingestion (:8081)**
```bash
cd backend/pipeline-ingestion
GITHUB_TOKEN=ghp_yourToken \
RABBITMQ_HOST=localhost RABBITMQ_PORT=5672 \
java -jar target/pipeline-ingestion.jar
```

**Terminal 2 — team-config (:8082)**
```bash
cd backend/team-config
JWT_SECRET=your-secret \
DB_URL="jdbc:h2:file:./data/teamconfig;DB_CLOSE_DELAY=-1" \
java -jar target/team-config.jar
```

**Terminal 3 — build-metrics (:8083)**
```bash
cd backend/build-metrics
JWT_SECRET=your-secret \
DB_URL="jdbc:h2:file:./data/buildmetrics;DB_CLOSE_DELAY=-1" \
RABBITMQ_HOST=localhost RABBITMQ_PORT=5672 \
java -jar target/build-metrics.jar
```

**Terminal 4 — auth-service (:8084)**
```bash
cd backend/auth-service
JWT_SECRET=your-secret \
DB_URL="jdbc:h2:file:./data/authservice;DB_CLOSE_DELAY=-1" \
ADMIN_PASSWORD=YourAdminPassword \
METRICS_URL=http://localhost:8083 \
java -jar target/auth-service.jar
```

Without the NGINX gateway, call each service directly on its own port. The gateway is only needed in Docker / Kubernetes.

---

## 4. GitHub PAT — required scopes

Go to **GitHub → Settings → Developer settings → Personal access tokens → Tokens (classic)**.

| Scope | Why |
|---|---|
| `repo` | Read private repository info and Actions data |
| `workflow` (read) | List and read workflow runs |

> **Public repos only:** a token with `public_repo` or no scopes is sufficient.

> **Fine-grained PATs:** grant **Actions: Read** and **Contents: Read** for each repo.

> **Rate limits:** GitHub allows 5,000 requests/hour per token. Set `GITHUB_TOKEN_SECONDARY` as a fallback.

---

## 5. Kubernetes deployment

The `k8s/` directory contains nine manifests applied in order.

### 5a. Push images (if building your own)

```bash
# From repo root — builds and pushes all four service images
./build-push.sh
```

The default image references in the manifests are `smriddhijain/<service>:1.0.0`. Edit `k8s/02-secret.yaml` and `k8s/01-configmap.yaml` with your own values before applying.

### 5b. Set credentials

Edit `k8s/02-secret.yaml` and base64-encode your values:

```bash
echo -n "ghp_yourToken" | base64
echo -n "your-jwt-secret-at-least-32-chars" | base64
echo -n "YourAdminPassword" | base64
```

Paste the results into the Secret manifest.

### 5c. Apply all manifests

```bash
kubectl apply -f k8s/
```

This creates, in order:
1. Namespace `lynceus`
2. ConfigMap (non-sensitive config)
3. Secret (tokens, passwords)
4. RabbitMQ Deployment + Service
5. pipeline-ingestion Deployment (2 replicas) + Service
6. team-config Deployment + Service + PersistentVolumeClaim
7. build-metrics Deployment + Service + PersistentVolumeClaim
8. auth-service Deployment + Service + PersistentVolumeClaim
9. NGINX Deployment + Service (LoadBalancer)

### 5d. Verify

```bash
kubectl get pods -n lynceus
kubectl get svc -n lynceus
```

The NGINX service exposes an external IP (or use `kubectl port-forward` on a local cluster).

---

## 6. First login and user management

On first startup `auth-service` bootstraps one admin account:

| Field | Default |
|---|---|
| Username | Value of `ADMIN_USERNAME` (default: `admin`) |
| Password | Value of `ADMIN_PASSWORD` |

Log in via `POST /api/auth/login` or through the React UI at `http://localhost:5173`.

**Change the password immediately** after first login via Admin Panel → Account → Change Password.

### Roles

| Role | Capabilities |
|---|---|
| `admin` | Manage teams, repos, users, release groups |
| `viewer` | View pipelines, tag runs into release groups |

### Brute-force protection

10 consecutive failed login attempts from the same IP within 5 minutes locks that IP out for 15 minutes.

---

## 7. Circuit breaker — configuration and behaviour

`auth-service` calls `build-metrics` via REST to include a metrics summary in the login response. This call is protected by a Resilience4j circuit breaker.

**Configured thresholds** (`auth-service/src/main/resources/application.yaml`):

| Setting | Value | Meaning |
|---|---|---|
| `slidingWindowSize` | 5 | Evaluate the last 5 calls |
| `failureRateThreshold` | 50% | Open the circuit if ≥ 50% of the last 5 calls fail |
| `waitDurationInOpenState` | 10 s | Stay open for 10 s before moving to half-open |
| `permittedNumberOfCallsInHalfOpenState` | 2 | Allow 2 test calls to decide whether to close |

**Fallback:** when the circuit is open, `auth-service` returns `MetricsSummary{healthy: false}` instead of an error. Login still succeeds — the metrics summary is simply marked unavailable.

**To demonstrate the circuit breaker:**

```bash
# 1. Show system healthy
curl http://localhost:80/api/metrics/summary

# 2. Stop build-metrics
docker compose stop build-metrics   # or: kubectl scale deploy build-metrics --replicas=0 -n lynceus

# 3. Send repeated login requests until the breaker opens
for i in {1..6}; do curl -s -o /dev/null -w "%{http_code}\n" \
  -X POST http://localhost:80/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"YourAdminPassword"}'; done

# 4. Restart build-metrics and show recovery
docker compose start build-metrics   # or: kubectl scale deploy build-metrics --replicas=1 -n lynceus
```

---

## 8. Environment variable reference

### pipeline-ingestion

| Variable | Required | Description |
|---|---|---|
| `GITHUB_TOKEN` | Yes | GitHub PAT with `repo` + `workflow` scopes |
| `GITHUB_TOKEN_SECONDARY` | No | Fallback PAT when primary hits rate limit |
| `GITHUB_API_URL` | No | Default `https://api.github.com`; override for GitHub Enterprise |
| `RABBITMQ_HOST` | Yes | RabbitMQ hostname (e.g. `rabbitmq` in Compose / k8s) |
| `RABBITMQ_PORT` | No | Default `5672` |
| `RABBITMQ_USER` | No | Default `guest` |
| `RABBITMQ_PASS` | No | Default `guest` |

### team-config

| Variable | Required | Description |
|---|---|---|
| `JWT_SECRET` | Yes | Random string ≥ 32 chars; must match all services |
| `DB_URL` | No | JDBC URL; default H2 in-memory for tests |
| `DB_DRIVER` | No | Default `org.h2.Driver` |
| `DB_USER` / `DB_PASS` | No | Default `sa` / empty |

### build-metrics

| Variable | Required | Description |
|---|---|---|
| `JWT_SECRET` | Yes | Must match all services |
| `DB_URL` / `DB_DRIVER` / `DB_USER` / `DB_PASS` | No | Same as team-config |
| `RABBITMQ_HOST` / `RABBITMQ_PORT` / `RABBITMQ_USER` / `RABBITMQ_PASS` | Yes | Same as pipeline-ingestion |

### auth-service

| Variable | Required | Description |
|---|---|---|
| `JWT_SECRET` | Yes | Must match all services |
| `ADMIN_USERNAME` | No | Default `admin` |
| `ADMIN_PASSWORD` | Yes | Initial admin password (used only on first startup) |
| `METRICS_URL` | No | Default `http://localhost:8083`; set to `http://build-metrics:8083` in Compose / k8s |
| `DB_URL` / `DB_DRIVER` / `DB_USER` / `DB_PASS` | No | Same as team-config |

### Frontend

| Variable | Required | Description |
|---|---|---|
| `VITE_API_BASE` | Yes | Gateway URL — `http://localhost:80` locally, external IP in production |
| `VITE_WORKFLOW_NAME` | No | Filter to a single workflow by name; leave blank to show all |
