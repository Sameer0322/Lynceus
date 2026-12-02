# Contributing to Lynceus

Thank you for considering a contribution!

## Getting started locally

### Prerequisites
- Java 21
- Maven 3.9+
- Node.js 18+ (for the React frontend)
- Docker + Docker Compose (required — four services + RabbitMQ run via Compose)

### Quick start with Docker Compose

```bash
git clone https://github.com/your-fork/Lynceus.git
cd Lynceus
cp .env.example .env
# Edit .env — set GITHUB_TOKEN, JWT_SECRET, ADMIN_PASSWORD
docker compose up --build
# Gateway at http://localhost:80
```

### Frontend (React)
```bash
cd frontend
cp .env.example .env.local
# VITE_API_BASE defaults to http://localhost:80 — no edits needed for local dev
npm install
npm run dev   # starts at http://localhost:5173
```

## Project layout

| Path | What it is |
|---|---|
| `frontend/` | React 18 + Vite frontend |
| `backend/pipeline-ingestion/` | Fetches GitHub Actions runs; publishes to RabbitMQ |
| `backend/team-config/` | Manages teams and repo memberships; own H2 database |
| `backend/build-metrics/` | Consumes RabbitMQ events; stores aggregated metrics; own H2 database |
| `backend/auth-service/` | Login, JWT, user/role management; Resilience4j circuit breaker; own H2 database |
| `backend/jwt-common/` | Shared JWT utility library (imported by team-config, build-metrics, auth-service) |
| `nginx/nginx.conf` | NGINX API gateway config — routes by URL prefix to each service |
| `k8s/` | Kubernetes manifests (namespace, configmap, secret, deployments, services, PVCs) |
| `docker-compose.yml` | One-command local startup (all services + RabbitMQ + gateway) |
| `.env.example` | Template for required environment variables |

## Making changes

- Open a branch from `master`.
- Keep commits focused — one logical change per commit.
- Run backend tests before submitting:
  ```bash
  cd backend
  mvn test
  ```
- Run frontend tests:
  ```bash
  cd frontend
  npm test
  ```
- Open a pull request against `master`. Describe what you changed and why.

## Reporting issues

Use [GitHub Issues](../../issues). Include steps to reproduce, expected behaviour, and actual behaviour.

## Code of conduct

Be respectful. We follow the [Contributor Covenant](https://www.contributor-covenant.org/).
