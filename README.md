# MediCore – Healthcare Management System

A full-stack portfolio application for managing **patients, doctors and appointments** in a small clinic, built with **Angular 22 + Spring Boot 4.1 (Java 21) + PostgreSQL**.

> ⚠️ **Synthetic data only.** MediCore is a learning and portfolio project. It is **not** a medical device and has **not** been assessed against UK GDPR, NHS DSPT, DCB0129/0160 or any other regulatory framework. Never enter real patient information.

![Dashboard](docs/screenshots/02-dashboard.png)

---

## Contents
1. [Features](#1-features)
2. [Technology stack](#2-technology-stack-exact-versions)
3. [Architecture](#3-architecture)
4. [Database (ER diagram)](#4-database)
5. [Project structure](#5-project-structure)
6. [Prerequisites](#6-prerequisites)
7. [Quick start with Docker](#7-quick-start-with-docker-compose)
8. [Running locally for development](#8-running-locally-for-development)
9. [Environment variables](#9-environment-variables)
10. [Demo accounts & roles](#10-authentication-and-roles)
11. [API overview](#11-api-overview)
12. [Testing](#12-testing)
13. [Deployment](#13-deployment)
14. [Screenshots](#14-screenshots)
15. [Troubleshooting](#15-troubleshooting)
16. [Project status & known limitations](#16-project-status--known-limitations)
17. [Future improvements](#17-future-improvements)
18. [Further documentation](#18-further-documentation)

---

## 1. Features

| Module | What it does |
|---|---|
| **Dashboard** | Total patients, doctors and appointments; today's appointments; scheduled / completed / cancelled counts; a 7-day bar chart; recently booked appointments. Every number comes from `GET /api/dashboard/statistics`. |
| **Patients** | Register, view, edit, search (name / email / phone), filter by gender, server-side pagination, profile page with appointment history. **Soft delete** (ADMIN only), blocked while the patient has upcoming appointments. |
| **Doctors** | Directory with search and filters (specialisation, day of week), profile with UK GMC number, weekly availability (working days, hours, slot length). Doctors can edit **their own** availability. |
| **Appointments** | Book through a live "free slots" picker, reschedule, complete, cancel (with a reason) and delete (ADMIN, cancelled only). **Double booking is prevented** by the service *and* by a PostgreSQL `EXCLUDE` constraint, which also covers concurrent requests. |
| **Auth & users** | JWT login, patient self-registration, `/me` profile, BCrypt hashing, four roles, protected Angular routes, ADMIN user management (create staff, activate/deactivate) and an **audit log**. |

## 2. Technology stack (exact versions)

| Layer | Technology | Version |
|---|---|---|
| Frontend | Angular (standalone components, signals, zoneless) | **22.2** |
| | Angular Material / CDK | 22.2 |
| | TypeScript | 6.0 |
| | RxJS | 7.8 |
| | Vitest (Angular's default unit-test runner) + jsdom | 5.1 |
| Backend | Java (LTS) | **21** |
| | Spring Boot (Spring Framework 7, Spring Security 7, Hibernate 7) | **4.1.2** |
| | Gradle (Kotlin DSL, via wrapper) | **9.9.0** |
| | springdoc-openapi (Swagger UI) | 3.1.0 |
| | JUnit Jupiter, Mockito, Testcontainers | managed by the Spring Boot BOM |
| Database | PostgreSQL | 17 (Docker image); schema tested on 16 |
| | Flyway | managed by the Spring Boot BOM |
| DevOps | Docker, Docker Compose, GitHub Actions, nginx 1.29 | — |

Version choices were checked in November 2026: Spring Boot 4.1.x is the current release line (4.0 OSS support ends 31 Dec 2026; 3.5 is already EOL). See [GRADLE_BUILD_GUIDE.md](GRADLE_BUILD_GUIDE.md).

## 3. Architecture

A **modular monolith**: one Spring Boot service with clear layers, one Angular SPA and one PostgreSQL database. No microservices, no message brokers. That is the right size for this domain, and it is easy to explain.

```mermaid
flowchart LR
    subgraph Browser
        A[Angular 22 SPA<br/>signals · router · guards · interceptor]
    end
    subgraph Docker["Docker Compose"]
        N[nginx<br/>static files + /api proxy]
        subgraph API["Spring Boot 4.1 API"]
            SEC[Security filter chain<br/>JWT bearer · CORS]
            C["Controllers<br/>@PreAuthorize"]
            S[Services<br/>business rules · audit]
            R[Repositories<br/>Spring Data JPA]
        end
        DB[(PostgreSQL 17<br/>Flyway migrations)]
    end
    A -- HTTPS JSON --> N
    N -- /api/* --> SEC --> C --> S --> R --> DB
```

Request flow example: *receptionist books an appointment*.

```mermaid
sequenceDiagram
    participant UI as Angular (AppointmentForm)
    participant I as authInterceptor
    participant F as Spring Security (JWT)
    participant C as AppointmentController
    participant S as AppointmentService
    participant DB as PostgreSQL
    UI->>I: POST /api/appointments
    I->>F: + Authorization: Bearer <jwt>
    F->>F: verify signature, expiry, issuer → ROLE_RECEPTIONIST
    F->>C: authenticated request
    C->>C: @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')") + @Valid body
    C->>S: create(request)
    S->>S: rules: future, working day, within hours, slot boundary
    S->>DB: overlap query (friendly 409)
    S->>DB: INSERT … (EXCLUDE constraint = race-proof)
    DB-->>S: ok / 23P01 conflict
    S-->>C: AppointmentResponse DTO
    C-->>UI: 201 Created + Location
```

Details, trade-offs and alternatives are in [ARCHITECTURE.md](ARCHITECTURE.md).

## 4. Database

```mermaid
erDiagram
    users ||--o{ user_roles : has
    roles ||--o{ user_roles : grants
    users |o--o| patients : "login for (optional)"
    users |o--o| doctors : "login for (optional)"
    doctors ||--|{ doctor_working_days : "works on"
    patients ||--o{ appointments : attends
    doctors ||--o{ appointments : holds
    users |o--o{ appointments : "created by"

    users {
        bigint id PK
        varchar email UK
        varchar password_hash
        varchar full_name
        boolean active
        timestamptz last_login_at
        timestamptz created_at
        timestamptz updated_at
    }
    roles {
        bigint id PK
        varchar name UK
    }
    user_roles {
        bigint user_id PK,FK
        bigint role_id PK,FK
    }
    patients {
        bigint id PK
        bigint user_id FK,UK
        varchar first_name
        varchar last_name
        date date_of_birth
        varchar gender
        varchar email
        varchar phone
        timestamptz deleted_at
    }
    doctors {
        bigint id PK
        bigint user_id FK,UK
        varchar specialisation
        varchar gmc_number UK
        time available_from
        time available_to
        int consultation_minutes
        timestamptz deleted_at
    }
    doctor_working_days {
        bigint doctor_id PK,FK
        varchar day_of_week PK
    }
    appointments {
        bigint id PK
        bigint patient_id FK
        bigint doctor_id FK
        date appointment_date
        time start_time
        time end_time
        varchar status
        varchar reason
        bigint version
        bigint created_by FK
    }
    audit_logs {
        bigint id PK
        varchar actor_email
        varchar action
        varchar entity_type
        bigint entity_id
        timestamptz created_at
    }
```

Full table-by-table documentation, constraints and indexes: [DATABASE_DOCUMENTATION.md](DATABASE_DOCUMENTATION.md).

## 5. Project structure

```
medicore/
├── backend/                         Spring Boot API (Gradle Kotlin DSL)
│   ├── build.gradle.kts  settings.gradle.kts  gradle.properties
│   ├── gradlew  gradlew.bat  gradle/wrapper/
│   ├── Dockerfile
│   └── src/
│       ├── main/java/com/medicore/
│       │   ├── config/       JwtProperties, Clock, OpenAPI
│       │   ├── security/     SecurityConfig, JwtConfig, JwtTokenService, CurrentUserService
│       │   ├── controller/   Auth, Patient, Doctor, Appointment, Dashboard, User
│       │   ├── service/      business logic + AuditService
│       │   ├── repository/   Spring Data repositories + Specifications
│       │   ├── entity/       JPA entities and enums
│       │   ├── dto/          request/response records (never entities)
│       │   ├── mapper/       entity ⇄ DTO converters
│       │   ├── exception/    ApiError + GlobalExceptionHandler
│       │   ├── validation/   @ValidPhoneNumber
│       │   └── util/         PaginationUtils
│       ├── main/resources/
│       │   ├── application.yml (+ -dev, -demo, -prod)
│       │   └── db/migration/V1, V2   db/demo/V3 (synthetic data)
│       └── test/java/com/medicore/   unit, MockMvc and Testcontainers tests
├── frontend/                        Angular 22 SPA
│   ├── Dockerfile  nginx.conf  proxy.conf.json
│   └── src/app/
│       ├── core/         layout (shell), config, notification service
│       ├── shared/       reusable components, pipes, directive, validators, utils
│       ├── features/     auth, dashboard, patients, doctors, appointments, users, profile
│       ├── models/       TypeScript interfaces mirroring the Java DTOs
│       ├── services/     HTTP services (one per API resource)
│       ├── guards/       authGuard, roleGuard, guestGuard
│       ├── interceptors/ authInterceptor (JWT + 401 handling)
│       └── testing/      shared test data
├── docs/                            screenshots, Postman collection
├── docker-compose.yml  .env.example  .github/workflows/ci.yml
└── *.md                             documentation set
```

## 6. Prerequisites

| Tool | Version | Needed for |
|---|---|---|
| Docker Desktop (or Docker Engine + Compose v2) | recent | Quick start, PostgreSQL, Testcontainers |
| JDK | 21 (Temurin recommended) | Backend development. Gradle itself is downloaded by the wrapper. |
| Node.js | 22.22+ or 24.15+ | Frontend development |
| IntelliJ IDEA / VS Code, Postman | optional | Development, API exploration |

You do **not** need to install Gradle or PostgreSQL yourself.

## 7. Quick start with Docker Compose

```bash
git clone <your-repo-url> medicore && cd medicore
cp .env.example .env
# put a real secret into .env:
#   JWT_SECRET=$(openssl rand -base64 48)
docker compose up --build
```

| URL | What |
|---|---|
| http://localhost:4200 | MediCore web app |
| http://localhost:8080/swagger-ui.html | Swagger UI |
| http://localhost:8080/actuator/health | Health check |

The first build downloads dependencies and takes a few minutes. Stop with `Ctrl+C`; reset the database with `docker compose down -v`.

## 8. Running locally for development

**1. Database**
```bash
docker compose up -d postgres        # PostgreSQL on localhost:5432 (medicore/medicore by default)
```

**2. Backend** (the `dev` profile is the default and has local-only defaults)
```bash
cd backend
./gradlew bootRun                    # Windows: gradlew.bat bootRun
```
Flyway creates the schema and loads the synthetic demo data on first start.

**3. Frontend**
```bash
cd frontend
npm install
npm start                            # http://localhost:4200, /api is proxied to :8080
```

## 9. Environment variables

| Variable | Used by | Default | Notes |
|---|---|---|---|
| `DB_URL` | backend | dev: `jdbc:postgresql://localhost:5432/medicore` | **Required** outside `dev` |
| `DB_USERNAME` / `DB_PASSWORD` | backend | dev: `medicore` / `medicore` | **Required** outside `dev` |
| `JWT_SECRET` | backend | dev-only placeholder | **Required** outside `dev`; ≥ 32 bytes (checked at startup) |
| `JWT_EXPIRATION_MINUTES` | backend | `60` | Access-token lifetime |
| `CORS_ALLOWED_ORIGINS` | backend | `http://localhost:4200` | Comma-separated |
| `SPRING_PROFILES_ACTIVE` | backend | `dev` | `dev`, `demo` (prod-like + demo data) or `prod` |
| `APP_TIME_ZONE` | backend | `Europe/London` | Used for "today" and "in the past" rules |
| `SWAGGER_ENABLED` | backend (prod) | `true` | Set `false` to hide Swagger in production |
| `POSTGRES_DB` / `POSTGRES_USER` / `POSTGRES_PASSWORD` | compose | `medicore` / `medicore` / — | PostgreSQL container |

## 10. Authentication and roles

Demo accounts are created by `db/demo/V3__insert_demo_data.sql` (dev/demo profiles only). **Password for all: `MediCore@2026`**

| Email | Role | Can do |
|---|---|---|
| `admin@medicore.example` | ADMIN | Everything, including deletes, doctor management, users and the audit log |
| `reception@medicore.example` | RECEPTIONIST | Register/edit patients, book/reschedule/cancel/complete appointments |
| `dr.patel@medicore.example` | DOCTOR | View patients, see **own** appointments, complete/cancel them, edit **own** availability |
| `dr.okafor@medicore.example` | DOCTOR | As above |
| `olivia.bennett@example.com` | PATIENT | See **own** record and appointments, cancel own future appointments |

The backend is the final authority: Angular route guards and `*appHasRole` only hide UI. Every request is re-checked by Spring Security (`@PreAuthorize`) and by ownership checks in the services.

## 11. API overview

Swagger UI: `http://localhost:8080/swagger-ui.html` (click **Authorize** and paste the `accessToken` from `/api/auth/login`). A Postman collection is in [`docs/MediCore.postman_collection.json`](docs/MediCore.postman_collection.json).

| Method | Path | Roles |
|---|---|---|
| POST | `/api/auth/login`, `/api/auth/register` | public |
| GET | `/api/auth/me` | any logged-in |
| GET | `/api/patients`, `/api/patients/{id}`, `/api/patients/{id}/appointments` | ADMIN, RECEPTIONIST, DOCTOR |
| GET | `/api/patients/me` | PATIENT |
| POST / PUT | `/api/patients`, `/api/patients/{id}` | ADMIN, RECEPTIONIST |
| DELETE | `/api/patients/{id}` | ADMIN |
| GET | `/api/doctors`, `/api/doctors/{id}`, `/api/doctors/specialisations`, `/api/doctors/{id}/available-slots?date=` | any logged-in |
| POST / PUT / DELETE | `/api/doctors`, `/api/doctors/{id}` | ADMIN |
| PATCH | `/api/doctors/{id}/availability` | ADMIN, or the doctor themself |
| GET | `/api/appointments`, `/api/appointments/{id}` | any logged-in (results scoped by role) |
| POST / PUT | `/api/appointments`, `/api/appointments/{id}` | ADMIN, RECEPTIONIST |
| PATCH | `/api/appointments/{id}/status` | role- and ownership-dependent |
| DELETE | `/api/appointments/{id}` | ADMIN (cancelled only) |
| GET | `/api/dashboard/statistics` | ADMIN, RECEPTIONIST, DOCTOR |
| GET / POST / PATCH | `/api/users`, `/api/users/{id}/status`, `/api/audit-logs` | ADMIN |

Request/response examples and error codes: [API_DOCUMENTATION.md](API_DOCUMENTATION.md).

## 12. Testing

```bash
# Backend – everything (needs Docker running for Testcontainers)
cd backend && ./gradlew test
# Backend – only tests that do not need Docker
./gradlew unitTest
# Frontend – Vitest, single run
cd frontend && npm run test:ci
```

| Suite | Count | Status in the build environment |
|---|---|---|
| Frontend (Vitest) | 12 files, 62 tests | ✅ **Executed: 62/62 passed** |
| Database schema (V1–V3 SQL on real PostgreSQL 16) | migrations + 6 constraint checks | ✅ **Executed manually** with `psql` |
| Backend unit + MockMvc + Testcontainers (JUnit 5/Mockito) | 12 classes | ⚠️ **Written but not executed**: see [section 16](#16-project-status--known-limitations) |

What each test verifies: [TESTING_GUIDE.md](TESTING_GUIDE.md).

## 13. Deployment

The stack runs anywhere Docker runs. For AWS, the low-cost path is a single EC2 instance (or Lightsail) running Docker Compose. The "grown-up" path is ECS Fargate + RDS PostgreSQL + Secrets Manager behind an ALB. Both are described step by step in [DOCKER_GUIDE.md](DOCKER_GUIDE.md#aws-deployment-guidance). Nothing in the project depends on a paid service.

## 14. Screenshots

These were captured from the real production Angular build, served against a mock API with the same synthetic data. A live backend was not available in the build environment.

| | |
|---|---|
| ![Login](docs/screenshots/01-login.png) | ![Patients](docs/screenshots/03-patients.png) |
| ![Patient detail](docs/screenshots/04-patient-detail.png) | ![Doctors](docs/screenshots/05-doctors.png) |
| ![Appointments](docs/screenshots/06-appointments.png) | ![Book appointment](docs/screenshots/07-book-appointment.png) |
| ![Form validation](docs/screenshots/08-patient-form-validation.png) | ![Users & audit](docs/screenshots/10-users.png) |

Mobile: ![Mobile dashboard](docs/screenshots/09-mobile-dashboard.png)

## 15. Troubleshooting

| Symptom | Cause / fix |
|---|---|
| `JWT_SECRET must be at least 32 bytes long` on startup | Set a longer `JWT_SECRET` (`openssl rand -base64 48`). |
| `Could not resolve placeholder 'DB_URL'` | You are running with the `demo`/`prod` profile without env vars. Use the default `dev` profile locally, or export the variables. |
| `Connection refused localhost:5432` | Start the DB: `docker compose up -d postgres`. |
| `Schema-validation: missing column …` | The database was created by an older schema. Run `docker compose down -v` (deletes data) and start again. |
| `Found non-empty schema(s) but no schema history table` | You pointed the app at a database that has tables Flyway did not create. Use an empty database. |
| Testcontainers: `Could not find a valid Docker environment` | Start Docker Desktop before `./gradlew test`, or run `./gradlew unitTest`. |
| Angular shows *Cannot reach the server* | The backend is not running on :8080, or `npm start` is not using `proxy.conf.json`. |
| Logged out unexpectedly | Your token expired (`JWT_EXPIRATION_MINUTES`). Sign in again. |
| `409 Conflict` when booking | Expected: the slot was taken (possibly by someone else just now). The slot list refreshes automatically. |
| Port 4200/8080/5432 already in use | Stop the other process, or change the left-hand port in `docker-compose.yml`. |
| `./gradlew: Permission denied` | `chmod +x backend/gradlew` |

## 16. Project status & known limitations

What is complete in this repository:
- the full source for the Angular frontend, the Spring Boot backend, the SQL migrations, Docker/Compose, CI and all documentation;
- the Angular unit tests, run with **62/62 passing**;
- the production Angular build, which succeeds;
- the database schema and demo data, applied to a real PostgreSQL 16 database, with the constraints exercised by hand.

**The Java backend has not yet been compiled or tested.** The build environment used to create the project blocked all Java dependency downloads (Maven Central, the Gradle plugin portal and Gradle distributions). It had no Docker daemon either. The backend code was written against the Spring Boot 4.1 / Spring Security 7 / Hibernate 7 / Testcontainers 2 APIs and passed a Java syntax check. Until you run `./gradlew build` on a normal machine, treat it as unverified. If anything fails, it will most likely be a dependency coordinate or a Spring Boot 4 package name, and the compiler will point at it directly.

Other limitations (deliberate, for simplicity):
- JWTs cannot be revoked before they expire (no refresh tokens or deny-list). A deactivated user keeps access until the token expires (60 minutes by default).
- The token is kept in `localStorage` (see the XSS trade-off in ARCHITECTURE.md).
- Doctors see global dashboard numbers, not only their own.
- Patients cannot book online. Booking is a front-desk task in this version.
- There are no email/SMS notifications, no password reset, and no recurring availability exceptions (holidays).

## 17. Future improvements

Refresh tokens with rotation and an httpOnly cookie · password reset by email · patient self-booking · appointment reminders (scheduled job + email) · doctor leave/holiday calendar · per-doctor dashboard · Playwright end-to-end tests in CI · OpenAPI-generated TypeScript client · structured logging with correlation IDs · Prometheus/Grafana metrics · infrastructure as code (Terraform) for AWS.

## 18. Further documentation

| File | Contents |
|---|---|
| [ARCHITECTURE.md](ARCHITECTURE.md) | Layers, request flow, security design, decisions and trade-offs |
| [DATABASE_DOCUMENTATION.md](DATABASE_DOCUMENTATION.md) | Tables, constraints, indexes, migrations, sample queries |
| [API_DOCUMENTATION.md](API_DOCUMENTATION.md) | Every endpoint with examples and error codes |
| [TESTING_GUIDE.md](TESTING_GUIDE.md) | Test strategy, what each test proves, commands |
| [ANGULAR_LEARNING_GUIDE.md](ANGULAR_LEARNING_GUIDE.md) | Angular explained through this codebase (for Java developers) |
| [GRADLE_BUILD_GUIDE.md](GRADLE_BUILD_GUIDE.md) | Gradle Kotlin DSL, wrapper, tasks, versions |
| [DOCKER_GUIDE.md](DOCKER_GUIDE.md) | Images, Compose, CI, AWS deployment |
| [INTERVIEW_PREPARATION.md](INTERVIEW_PREPARATION.md) | 160 Q&As, project pitch, presentation script |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Branching, commits, code style, PR checklist |
