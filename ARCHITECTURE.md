# MediCore – Architecture

This document explains **how MediCore is built and why**. Each section ends with the trade-offs, because interviewers usually care more about *why* than *what*.

---

## 1. System context

```mermaid
flowchart TB
    U1[Receptionist] & U2[Doctor] & U3[Administrator] & U4[Patient] --> FE
    FE[Angular SPA<br/>served by nginx] -->|JSON over HTTP /api| BE[Spring Boot API]
    BE -->|JDBC| DB[(PostgreSQL)]
    BE -.->|Swagger UI / OpenAPI| DEV[Developers / Postman]
```

| Container | Responsibility | Technology |
|---|---|---|
| Frontend | UI, client-side validation, routing, token storage | Angular 22, Angular Material, nginx |
| Backend | Business rules, authorisation, validation, persistence, audit | Spring Boot 4.1, Spring Security 7, JPA/Hibernate 7 |
| Database | Durable storage, integrity constraints, double-booking guard | PostgreSQL 17 + Flyway |

## 2. Why a modular monolith?

**Decision:** one deployable backend organised by layers, rather than microservices.

- The domain is small (five aggregates) and owned by one team (one developer).
- One transaction can cover "book appointment + write audit entry". Across microservices that would need a saga or an outbox.
- There is one thing to deploy, monitor and debug.

**Trade-off:** each part cannot scale or be released on its own. **Mitigation:** the packages have clear dependencies (controller → service → repository), so a module such as appointments could later be extracted (Spring Modulith would enforce those boundaries).

## 3. Backend layers

```mermaid
flowchart LR
    HTTP((HTTP)) --> F[Security filter chain<br/>JWT verification]
    F --> C["controller<br/>HTTP ⇄ DTO, @Valid, @PreAuthorize"]
    C --> S[service<br/>business rules, @Transactional, audit]
    S --> R[repository<br/>Spring Data JPA, Specifications]
    R --> E[(entity<br/>JPA mapping)]
    S --> M[mapper<br/>entity → DTO]
    C -.exceptions.-> X[exception<br/>GlobalExceptionHandler → ApiError]
```

| Package | Rule of thumb |
|---|---|
| `controller` | Thin. Maps HTTP to service calls. No business logic. Declares *which roles* may call it. |
| `service` | All business rules and transactions. Decides *whose data* a caller may see. |
| `repository` | Data access only. Derived queries, JPQL, Specifications for dynamic filters. |
| `entity` | JPA mapping of tables. Never returned from controllers. |
| `dto` | Java `record`s describing the API contract (request/response). |
| `mapper` | Hand-written static converters: easy to read and debug, no code generation. |
| `exception` | Domain exceptions plus one `@RestControllerAdvice` that turns them into a consistent `ApiError`. |
| `security` | Filter chain, JWT encoder/decoder, password hashing, current-user helper. |
| `config` | Type-safe properties, `Clock`, OpenAPI. |
| `validation`, `util` | Custom Bean Validation constraint, safe pagination. |

### Why DTOs and not entities in the API?
- **Security:** an entity serialised by accident could leak `passwordHash` or lazy relations.
- **Stability:** the database can change without breaking the API contract.
- **No lazy-loading surprises:** `spring.jpa.open-in-view=false`, and DTOs are built inside the service transaction.

### Transactions
`@Transactional` sits on service methods: read-only for queries, read-write for commands. JPA *dirty checking* means an `update` only modifies the managed entity and Hibernate writes the change at commit, so no explicit `save()` call is needed.

## 4. Double-booking protection

A recurring interview topic: *"How do you stop two receptionists booking the same slot at the same moment?"*

| Layer | Mechanism | Purpose |
|---|---|---|
| UI | Only free slots from `/available-slots` are offered | Good UX, not security |
| Service | `existsDoctorOverlap(...)` before insert | Clear 409 message in the normal case |
| Database | `EXCLUDE USING gist (doctor_id WITH =, tsrange(start, end) WITH &&) WHERE status <> 'CANCELLED'` | **Race-proof**: the second concurrent INSERT is rejected (SQLState 23P01) |
| Service | `saveAndFlush` inside `try/catch DataIntegrityViolationException` → `ConflictException` | Turns the DB rejection into the same 409 |

**Alternatives considered**

| Option | Why not chosen |
|---|---|
| `SERIALIZABLE` isolation | Correct but causes retries on unrelated transactions and needs retry logic. |
| `SELECT … FOR UPDATE` on the doctor row | Works, but serialises *all* bookings for a doctor and is easy to forget on one code path. |
| Unique index on `(doctor_id, date, start_time)` | Only catches identical start times, not overlaps such as 10:00–10:30 vs 10:15–10:45. |
| Distributed lock (Redis) | Extra infrastructure for a problem the database can solve itself. |

Optimistic locking (`@Version`) additionally stops two users silently overwriting each other's *edits* of the same appointment.

## 5. Security design

```mermaid
sequenceDiagram
    participant B as Browser
    participant A as AuthController / AuthService
    participant DB as users table
    B->>A: POST /api/auth/login {email, password}
    A->>DB: find by email (case-insensitive)
    A->>A: BCrypt.matches(password, hash) – dummy hash if user missing (timing-safe)
    A->>A: active? → JwtTokenService.issueToken (HS256)
    A-->>B: { accessToken, expiresAt, user }
    Note over B: Angular stores the token, authInterceptor adds<br/>Authorization: Bearer <token> to /api calls
    B->>A: GET /api/patients  (Bearer token)
    Note over A: BearerTokenAuthenticationFilter → NimbusJwtDecoder<br/>verifies signature + exp + iss → ROLE_* authorities
```

| Concern | Implementation |
|---|---|
| Password storage | BCrypt (strength 10). Plain text is never stored or logged; request DTOs override `toString()` to mask passwords. |
| Authentication | Stateless JWT (HS256) via **Spring Security's OAuth2 Resource Server** support, not a hand-written filter. |
| Token contents | `sub` (email), `uid`, `name`, `roles`, `iss`, `iat`, `exp`. **No patient data**: JWTs are only Base64-encoded, not encrypted. |
| Secret management | `JWT_SECRET` env var. Startup fails if it is shorter than 32 bytes. No production defaults in the code. |
| Authorisation (who may call) | URL rules (`/api/**` authenticated) + `@PreAuthorize` on each controller method. |
| Authorisation (whose data) | Services restrict DOCTOR/PATIENT callers to their own appointments; violations throw `AccessDeniedException` → 403. |
| CSRF | Disabled, which is safe because authentication uses a header, not cookies. |
| CORS | Allow-list from `CORS_ALLOWED_ORIGINS`. In Docker, nginx serves the UI and API on one origin, so CORS is not even needed. |
| Errors | Generic messages to clients; details only in server logs. `include-stacktrace: never`. |
| Login enumeration | Same message and similar timing for "no such user" and "wrong password". |
| Audit | `audit_logs` records who did what to which record. Details are short and non-clinical. |
| Data minimisation | Patients have contact and demographic fields only; no NHS number or clinical history. |

### Token storage trade-off (localStorage vs httpOnly cookie)

| | localStorage + Authorization header (**chosen**) | httpOnly, Secure, SameSite cookie |
|---|---|---|
| XSS | A script injected into the page *can* read the token | The token cannot be read by JavaScript |
| CSRF | Not vulnerable (the browser does not send it automatically) | Needs SameSite and/or CSRF tokens |
| Simplicity | Very simple; works across origins | Needs cookie configuration and refresh-token flow |

Angular escapes template output by default and the nginx CSP restricts scripts to `'self'`, which reduces XSS risk. For real patient data, the recommended upgrade is a short-lived access token in memory plus a refresh token in an httpOnly cookie.

### Why no logout endpoint?
JWTs are stateless: the server keeps no session to destroy, so logout removes the token on the client. Revocation would need a deny-list or short-lived access tokens with refresh tokens. That is listed as a future improvement.

## 6. Frontend architecture

```mermaid
flowchart TB
    R[app.routes.ts<br/>lazy loadComponent] --> G{authGuard / roleGuard}
    G --> SH[Shell layout<br/>sidenav + toolbar]
    SH --> P[Feature pages<br/>dashboard · patients · doctors · appointments · users · profile]
    P --> SV[HTTP services<br/>PatientService, …]
    SV --> HC[HttpClient] --> INT[authInterceptor] --> API[(Spring Boot /api)]
    P --> SC[Shared components<br/>PageHeader · StatCard · StatusChip · BarChart · ConfirmDialog]
    AUTH[AuthService<br/>signals: currentUser, isLoggedIn] --> G & INT & SH & P
```

| Decision | Why |
|---|---|
| Standalone components, no NgModules | Current Angular default; less boilerplate; easier lazy loading. |
| Zoneless + signals | Angular 21+ creates zoneless apps. Component state lives in `signal()`s, so change detection is precise and predictable. |
| RxJS for events, signals for state | HTTP calls, search-as-you-type and dialog results are *streams*. "Current user", "list of patients" and "loading" are *state*. See the Angular guide. |
| `OnPush` everywhere | Re-render only when inputs or signals change. |
| Feature folders | Code for "patients" lives together, which scales better than one folder per file type. |
| Relative API base `/api` | Same build works in dev (Angular proxy) and Docker (nginx proxy); no CORS in production. |
| Functional guards and interceptors | Modern API: plain functions using `inject()`, easy to test. |
| Angular Material + self-hosted fonts | Accessible components; no calls to Google Fonts from a healthcare page. |

## 7. Error-handling contract

Every error response has the same shape:

```json
{
  "timestamp": "2026-11-12T10:15:30Z",
  "status": 409,
  "error": "Conflict",
  "message": "Dr Anika Patel already has an appointment at that time",
  "path": "/api/appointments",
  "fieldErrors": []
}
```

| Status | When |
|---|---|
| 400 | Bean Validation failure (`fieldErrors` filled), malformed JSON, wrong parameter type, business-rule violation |
| 401 | Missing/invalid/expired token, wrong credentials, disabled account |
| 403 | Authenticated but not allowed (role or ownership) |
| 404 | Unknown or soft-deleted record |
| 409 | Duplicate email/GMC number, double booking, optimistic-lock conflict, DB constraint |
| 500 | Unexpected; logged server-side, generic message to the client |

Angular's `errorMessage()` helper shows `message` (or the field errors) in a snackbar. The interceptor turns any 401 into "session expired → login".

## 8. Configuration profiles

| Profile | Purpose | Demo data | Defaults for secrets |
|---|---|---|---|
| `dev` (default) | `./gradlew bootRun` on a laptop | Yes | Local-only defaults |
| `demo` | Docker Compose demo | Yes | None: env vars required |
| `prod` | Real deployment | No | None: env vars required |

## 9. Observability (current and next)

- **Current:** `/actuator/health` for container health checks; SLF4J logging; audit log table.
- **Next:** JSON logs with correlation IDs, Micrometer + Prometheus metrics (booking rate, 409 rate), tracing via OpenTelemetry.

## 10. Scaling path

1. Run more stateless API replicas behind a load balancer. JWTs make this trivial because there are no sticky sessions.
2. Use RDS PostgreSQL with read replicas for reporting/dashboard queries.
3. Cache rarely changing data (doctor directory, specialisations) with Spring Cache.
4. If one module's needs diverge (for example notifications), extract it, with an outbox table + message broker for events.
