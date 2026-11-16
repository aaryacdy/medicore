# MediCore – Docker, CI and Deployment Guide

## 1. What runs where

```mermaid
flowchart LR
    B[Browser] -->|:4200| N[frontend container<br/>nginx: Angular files + /api proxy]
    N -->|backend:8080| A[backend container<br/>Spring Boot jar, non-root]
    A -->|postgres:5432| P[(postgres container<br/>named volume postgres-data)]
    B -.->|:8080 Swagger, Postman| A
```

| Service | Image | Port | Notes |
|---|---|---|---|
| `postgres` | `postgres:17-alpine` | 5432 | Health check `pg_isready`; data in volume `postgres-data` |
| `backend` | built from `backend/Dockerfile` | 8080 | Starts after Postgres is healthy; profile `demo` |
| `frontend` | built from `frontend/Dockerfile` | 4200 → 80 | Starts after the backend is healthy |

## 2. Commands

```bash
cp .env.example .env                       # then set JWT_SECRET (openssl rand -base64 48)
docker compose up --build                  # build + start everything (Ctrl+C to stop)
docker compose up -d --build               # in the background
docker compose ps                          # status and health
docker compose logs -f backend             # follow backend logs
docker compose exec postgres psql -U medicore -d medicore
docker compose down                        # stop, keep data
docker compose down -v                     # stop AND delete the database volume (fresh demo data)
docker compose up -d postgres              # only the database (for local development)
```

## 3. The Dockerfiles

### backend/Dockerfile (multi-stage)
1. **Build stage** (`eclipse-temurin:21-jdk`): copies only the Gradle files first, runs `./gradlew dependencies` (a cached layer that is reused while `build.gradle.kts` is unchanged), then copies `src` and runs `./gradlew bootJar -x test` **using the wrapper**.
2. **Runtime stage** (`eclipse-temurin:21-jre`): copies only the jar, creates a **non-root** user, and sets `-XX:MaxRAMPercentage=75` so the JVM respects container memory limits. The health check opens a TCP connection to port 8080 (no curl needed).

Tests are skipped inside the image because they run in CI, where Docker is available for Testcontainers.

### frontend/Dockerfile (multi-stage)
1. **Build stage** (`node:22-alpine`): `npm ci` (exact lockfile versions) → `npm run build:prod`.
2. **Runtime stage** (`nginx:1.29-alpine`): serves `dist/frontend/browser` with `nginx.conf`:
   - `try_files … /index.html` so deep links like `/patients/3` work (SPA routing);
   - `/api/` is proxied to `backend:8080`, so the browser sees **one origin** and needs no CORS;
   - long cache headers for hashed JS/CSS; gzip;
   - security headers: CSP, `X-Frame-Options: DENY`, `nosniff`, `Referrer-Policy`.

## 4. Environment configuration

`docker-compose.yml` reads `.env` (git-ignored). `POSTGRES_PASSWORD` and `JWT_SECRET` use the `${VAR:?message}` syntax, so Compose **refuses to start** if they are missing, instead of silently using an insecure default. All variables are listed in the README.

## 5. GitHub Actions CI (`.github/workflows/ci.yml`)

| Job | Steps |
|---|---|
| `backend` | checkout → Java 21 (Temurin) → `gradle/actions/setup-gradle` (caching) → `./gradlew build` (compiles + **all tests, including Testcontainers**: GitHub's Ubuntu runners have Docker) → upload the HTML test report if anything fails |
| `frontend` | checkout → Node 22 with npm cache → `npm ci` → `npm run test:ci` → `npm run build:prod` |
| `docker` | after both pass, builds both images to prove the Dockerfiles work |

A failing step fails the workflow, shows a red ❌ on the commit/PR and (with branch protection) blocks merging.

## 6. AWS deployment guidance

Nothing in MediCore *requires* a paid service. These are two realistic options.

### Option A – single EC2 instance with Docker Compose (simplest, cheapest)
1. Launch an Ubuntu EC2 instance (t3.small or larger; check the current AWS Free Tier terms). Security group: allow 22 from your IP only, and 80/443 from anywhere.
2. Install Docker Engine + the Compose plugin.
3. `git clone` the repository, create `.env` with strong secrets, and set `CORS_ALLOWED_ORIGINS=https://your-domain`.
4. Change the frontend port mapping to `80:80` (or put Caddy or nginx with Let's Encrypt in front for HTTPS).
5. `docker compose up -d --build`.
6. Back up the `postgres-data` volume (e.g. a nightly `pg_dump` to S3).

### Option B – managed services (production-shaped)
```mermaid
flowchart LR
    U[Users] --> CF[CloudFront] --> S3[(S3: Angular build)]
    U --> ALB[Application Load Balancer<br/>HTTPS via ACM] --> ECS[ECS Fargate service<br/>backend image from ECR]
    ECS --> RDS[(RDS PostgreSQL<br/>Multi-AZ, encrypted)]
    ECS -.secrets.-> SM[Secrets Manager<br/>JWT_SECRET, DB password]
    ECS -.logs.-> CW[CloudWatch Logs]
```
1. **ECR:** push the backend image (`docker build`, `docker tag`, `docker push`).
2. **RDS PostgreSQL:** private subnets, encryption at rest, automated backups. Flyway migrates it on first start.
3. **Secrets Manager:** store `DB_PASSWORD` and `JWT_SECRET`; reference them in the ECS task definition.
4. **ECS Fargate:** task with `SPRING_PROFILES_ACTIVE=prod`, `DB_URL=jdbc:postgresql://<rds-endpoint>:5432/medicore`, the health check on `/actuator/health`, and 2+ tasks behind the ALB (JWT is stateless, so no sticky sessions are needed).
5. **Frontend:** `npm run build:prod` → upload `dist/frontend/browser` to S3 → CloudFront, with a behaviour routing `/api/*` to the ALB (one origin, no CORS) and a 403/404 → `/index.html` rule for SPA routing.
6. **CI/CD:** extend the GitHub workflow with OIDC (`aws-actions/configure-aws-credentials`), push to ECR, then `aws ecs update-service --force-new-deployment`.

**Before handling any real patient data:** UK GDPR/DPA 2018 assessment (DPIA), NHS DSPT if applicable, clinical safety (DCB0129), penetration testing, audit-log retention policy, UK data residency (eu-west-2 London). MediCore has **not** done any of this.

## 7. Troubleshooting

| Problem | Fix |
|---|---|
| `JWT_SECRET must be set` from Compose | Create `.env` from `.env.example` and set the value |
| Backend restarts with `password authentication failed` | The volume was created with a different password → `docker compose down -v` |
| Frontend shows 502 on `/api` | The backend is not healthy yet: `docker compose logs backend` |
| Port already allocated | Another process uses 4200/8080/5432 → change the left-hand port in `docker-compose.yml` |
| Out of memory during the Angular build | Give Docker Desktop at least 4 GB RAM |
