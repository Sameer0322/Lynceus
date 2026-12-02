# Lynceus

A self-hosted **GitHub Actions release tracking dashboard** built as a microservices application.

Lynceus aggregates CI/CD pipeline runs across many repositories into logical teams and named release groups, with a React frontend, an NGINX API gateway, and four independent backend services communicating over REST and RabbitMQ.

---

## Core principle — Database-per-Service

Every service owns its data exclusively. No service reads another service's database directly; all cross-service data flows happen through well-defined APIs or message queues. This keeps each service independently deployable and prevents tight coupling at the data layer.

---

## Architecture

```
Browser
  │
  ▼
NGINX API Gateway (:80)
  ├── /api/auth/     →  auth-service      (:8084)  ──REST──▶  build-metrics
  ├── /api/github/   →  pipeline-ingestion (:8081) ──MQ──▶  RabbitMQ
  ├── /api/teams     →  team-config       (:8082)
  └── /api/metrics   →  build-metrics     (:8083)  ◀──MQ──  RabbitMQ
```

---

## Services

| # | Service | Responsibility | Tech stack | Own data store | Key endpoints |
|---|---|---|---|---|---|
| 1 | `pipeline-ingestion` | Fetches GitHub Actions runs via GitHub API and publishes raw run events to RabbitMQ | Java 21, Spring Boot | — (stateless) | `GET /api/github/runs`, `GET /health` |
| 2 | `team-config` | Manages teams and their repository memberships | Java 21, Spring Boot, Spring JDBC | H2 (file) | `GET/POST /api/teams`, `GET /health` |
| 3 | `build-metrics` | Consumes run events from RabbitMQ and stores aggregated build metrics | Java 21, Spring Boot, Spring JDBC | H2 (file) | `GET /api/metrics/summary`, `GET /health` |
| 4 | `auth-service` | Handles user registration, login, JWT issuance, and role management | Java 21, Spring Boot, Spring Security | H2 (file) | `POST /api/auth/login`, `POST /api/auth/register`, `GET /health` |

---

## Service communication

| From → To | Style | Sync / Async | Why | Behaviour on failure |
|---|---|---|---|---|
| `pipeline-ingestion` → RabbitMQ → `build-metrics` | Message Queue | Async | Ingestion and storage are independent; build-metrics can lag or restart without blocking GitHub fetches | Messages queue up; build-metrics processes them when it recovers |
| `auth-service` → `build-metrics` | REST (resilience4j circuit breaker) | Sync | Auth needs the current metrics summary immediately to include in the login response | Circuit opens after 50% failure rate (window 5); returns a safe fallback `MetricsSummary{healthy:false}` |
| Browser → all services | REST via NGINX gateway | Sync | UI needs immediate responses for all CRUD operations | Gateway returns 502 if the upstream is down |

---

## Architectural components

| Component | Implementation | What it provides |
|---|---|---|
| **API Gateway** | NGINX (`nginx/nginx.conf`) | Single entry point; routes by URL prefix to the correct service; hides internal ports from the browser |
| **Message Queue** | RabbitMQ 3.13 | Decouples pipeline ingestion from metrics storage; async fan-out |
| **Circuit Breaker** | Resilience4j 2.2 (`auth-service`) | Protects auth-service from build-metrics failures; threshold 50%, wait 10 s, half-open permits 2 |
| **Service Registry** | Kubernetes DNS | Services resolve each other by name (`http://build-metrics:8083`) without hard-coded IPs |

---

## Quick start

**Option A — Docker Compose (recommended for local dev)**

```bash
cp .env.example .env
# Edit .env — set GITHUB_TOKEN, JWT_SECRET, ADMIN_PASSWORD
docker compose up --build
```

The gateway is at `http://localhost:80`. The React frontend is served from the `frontend/` directory separately (see below) or can be added to the Compose file.

**Option B — Kubernetes**

```bash
kubectl apply -f k8s/
```

Images are pre-pushed to Docker Hub as `smriddhijain/<service>:1.0.0`.

See [Manual.md](Manual.md) for the full step-by-step guide.

---

## Tech stack

| Layer | Choice |
|---|---|
| Frontend | React 18, Vite |
| API Gateway | NGINX |
| Services (×4) | Java 21, Spring Boot 3, Spring JDBC |
| Async messaging | RabbitMQ 3.13 |
| Circuit breaker | Resilience4j 2.2 |
| Auth | JWT (HMAC-SHA), BCrypt, Spring Security |
| Database (each service) | H2 file-based (local / k8s), PostgreSQL-compatible schema |
| Container runtime | Docker, Docker Compose |
| Orchestration | Kubernetes (manifests in `k8s/`) |

---

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md).

## Security

See [SECURITY.md](SECURITY.md) for how to report vulnerabilities.

## Changelog

See [CHANGELOG.md](CHANGELOG.md).

## License

[Apache 2.0](LICENSE)
