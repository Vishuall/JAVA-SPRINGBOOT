# Stock Trading Platform: Learning Roadmap

A step-by-step plan for building a stock trading platform while learning:
**React, Java Spring Boot, PostgreSQL, Kafka (microservices), AWS, Docker, and Kubernetes.**

Repository layout:

```
JAVA SPRINGBOOT/
├── frontend/      React app (Vite + TypeScript)
├── backend/       Spring Boot microservices (Maven multi-module)
├── infra/         (later) Docker Compose, Kubernetes manifests, Terraform/CDK for AWS
└── ROADMAP.md
```

Each phase ends with something runnable and verifiable. Do not start a phase until the previous one works.

---

## Phase 0: Foundations and tooling (Week 1)

Goal: a working machine and a Git repository on GitHub.

- Install: JDK 21, Maven, Node.js 20+, Docker Desktop, Git, PostgreSQL client (or DBeaver), an IDE (IntelliJ or VS Code), AWS CLI, kubectl.
- Learn basic Git: branch, commit, push, pull request.
- Create the GitHub repository and push the `frontend/` and `backend/` folders.
- Add `.gitignore` (node_modules, target/, .env, IDE files) and a root `README.md`.

**Done when:** `java -version`, `node -v`, `docker run hello-world` all work and the repo is on GitHub.

---

## Phase 1: Learn the basics of each tool (Weeks 2–4)

Build tiny throwaway examples, not the trading app yet.

| Tech | Practice exercise |
|---|---|
| Java / Spring Boot | REST `GET /hello`, then a `Stock` entity with CRUD endpoints |
| PostgreSQL | Create `stocks` and `orders` tables by hand; write SELECT/JOIN/GROUP BY queries |
| Spring Data JPA | Replace hand-written SQL with repositories; add Flyway migrations |
| React | Vite app with a list component, `useState`, `useEffect`, and fetch from the Spring API |
| Docker | Containerize the Spring app and a Postgres container; connect them with Docker Compose |
| Kafka | Run Kafka locally (Docker); produce and consume a "hello" message from Spring |

**Done when:** you can explain each tool's role and run a small full-stack hello-world end to end.

---

## Phase 2: Architecture design (Week 5)

Decide the architecture before coding the real system.

### Target microservices

| Service | Responsibility | Owns database? |
|---|---|---|
| `user-service` | Registration, login, JWT auth, profiles | Yes (users DB) |
| `market-data-service` | Ingests and publishes stock prices (simulated first) | Yes (prices DB or time-series table) |
| `order-service` | Accepts buy/sell orders, validates, publishes `OrderPlaced` | Yes (orders DB) |
| `portfolio-service` | Holdings, positions, P&L; consumes trade events | Yes (portfolio DB) |
| `wallet-service` | Cash balance, reserves funds for orders | Yes (wallet DB) |
| `notification-service` | Sends alerts (email/WebSocket) on order fills | No (stateless) |
| `api-gateway` | Single entry point, routing, auth check | No |

### Kafka topics (event flow)

```
order-service ──OrderPlaced──▶ wallet-service ──FundsReserved──▶ matching-engine*
matching-engine* ──OrderFilled──▶ portfolio-service, wallet-service, notification-service
market-data-service ──PriceUpdated──▶ portfolio-service, frontend (via WebSocket)
```

\* A simple `trade-execution-service` (or a module inside order-service) that matches orders against prices.

### Rules to learn
- **Database per service.** Services never read each other's tables.
- **Events for cross-service changes**, REST for synchronous queries.
- **Idempotent consumers** (Kafka delivers at-least-once; handle duplicates).
- **Outbox pattern** for reliable "save to DB and publish event" in the same transaction.

**Done when:** you have a diagram (draw.io or Excalidraw) and a short written list of which service owns which data.

---

## Phase 3: Build the monolith-first MVP (Weeks 6–8)

Before splitting into microservices, build the logic once so you understand the domain.

- Backend: a single Spring Boot app with user, order, and portfolio modules.
- Database: PostgreSQL schema with Flyway migrations (users, stocks, orders, holdings, transactions).
- Security: Spring Security + JWT login.
- Frontend (React):
  - Login and register pages
  - Stock list with live price (polling first)
  - Buy/sell order form
  - Portfolio page
- Tests: JUnit 5 + Testcontainers for the repository layer; Vitest + React Testing Library for components.

**Done when:** a user can log in, place a buy order, and see it in the portfolio.

---

## Phase 4: Split into microservices with Kafka (Weeks 9–12)

Now break the monolith apart, one service at a time.

1. Extract `market-data-service`: it publishes `PriceUpdated` to Kafka.
2. Extract `order-service`: it publishes `OrderPlaced`.
3. Extract `wallet-service` and `portfolio-service`: they consume events.
4. Add `notification-service`.
5. Add `api-gateway` (Spring Cloud Gateway) in front of everything.
6. Switch the frontend from polling to WebSocket updates for prices and order status.

Learn along the way:
- Kafka: topics, partitions, consumer groups, offsets, dead-letter topics, schema (Avro or JSON Schema).
- Spring for Apache Kafka: `KafkaTemplate`, `@KafkaListener`.
- Service-to-service calls (OpenFeign or WebClient) and timeouts/retries (Resilience4j).

**Done when:** placing an order produces events that update the wallet and portfolio in separate services, and a killed consumer catches up after restart.

---

## Phase 5: Scale the database (Weeks 13–14)

This is where you go deep on PostgreSQL. We will do this in detail when you reach it.

- Indexing and `EXPLAIN ANALYZE` on hot queries (order history, portfolio lookup).
- Connection pooling (HikariCP) and sizing.
- Read replicas for reporting and price queries.
- Partitioning the `prices` / `trades` tables by time.
- Caching hot data (Redis) and when not to use it.
- Schema migrations with zero downtime.

**Done when:** you can show query plans before and after tuning, and explain your replica and partitioning choices.

---

## Phase 6: Containerize (Weeks 15–16)

- Write a `Dockerfile` for each service (multi-stage builds, non-root user, layered jars).
- Write `frontend/Dockerfile` (build with Node, serve static files with Nginx).
- Write `infra/docker-compose.yml` to run: all services, PostgreSQL (one per service), Kafka + Zookeeper or KRaft, and the frontend.
- Add health checks and environment-based config.

**Done when:** `docker compose up` starts the whole platform and the React app trades end to end.

---

## Phase 7: CI/CD and GitHub (Week 17)

- GitHub Actions workflows:
  - `frontend-ci.yml`: install, lint, test, build on every PR touching `frontend/`.
  - `backend-ci.yml`: Maven build and tests on every PR touching `backend/`.
  - `docker.yml`: build and push images to Amazon ECR on merge to `main`.
- Branch protection on `main`; PRs required.
- Dependabot for npm and Maven.

**Done when:** a pull request runs all tests automatically and merging builds and pushes images.

---

## Phase 8: AWS (Weeks 18–20)

| Need | AWS service |
|---|---|
| Container images | ECR |
| Relational DB | RDS for PostgreSQL (or Aurora PostgreSQL) |
| Kafka | Amazon MSK (or MSK Serverless) |
| Frontend hosting | S3 + CloudFront |
| Secrets | Secrets Manager |
| Networking | VPC, public/private subnets, security groups |
| Cluster | EKS (for Phase 9) |
| Logs and metrics | CloudWatch |
| Infrastructure as code | Terraform (or AWS CDK) |

**Done when:** the platform runs in AWS in a dev environment, created entirely from code.

---

## Phase 9: Kubernetes (Weeks 21–24)

- Learn core objects: Pod, Deployment, Service, Ingress, ConfigMap, Secret, HPA.
- Local practice with `kind` or Minikube first.
- Deploy to Amazon EKS:
  - One Deployment + Service per microservice
  - Ingress (AWS Load Balancer Controller) in front of the gateway
  - Horizontal Pod Autoscaler on order-service
  - Liveness and readiness probes
- Optional: Helm charts, then Argo CD for GitOps deployments.

**Done when:** a push to `main` deploys a new version to EKS, and scaling order-service under load works.

---

## Phase 10: Observability and hardening (Weeks 25–26)

- Logs: structured JSON logs to CloudWatch.
- Metrics: Spring Boot Actuator + Micrometer + Prometheus + Grafana.
- Tracing: OpenTelemetry across HTTP and Kafka messages.
- Security: secrets out of code, least-privilege IAM, HTTPS, rate limiting at the gateway.
- Load test with k6 or JMeter before any "production" claims.

---

## Suggested order of work from here

1. Finish Phase 0 (tools + GitHub repo).
2. Phase 1 hello-world per tech, in `backend/` and `frontend/`.
3. Review the architecture in Phase 2 together, then decide the final service list.
4. Begin Phase 3 (monolith MVP).

## Open decisions (to confirm with you before we build)

- Real market data or simulated prices? (Simulated is recommended for learning; real feeds need paid API keys.)
- Matching engine: simple price-match rules (recommended first) or order book?
- Auth: build our own JWT login (recommended for learning) or use AWS Cognito later?
- Repo: a single monorepo (recommended, matches the `frontend/` + `backend/` layout) or separate repos?
