# MediCore – Testing Guide

## 1. Strategy (the test pyramid)

```mermaid
flowchart TB
    E2E["Integration (few, slow, most realistic)<br/>ApiFlowIT, DatabaseIT – Spring context + real PostgreSQL via Testcontainers"]
    WEB["Web layer (some)<br/>@WebMvcTest + MockMvc – HTTP status, JSON, validation, security rules"]
    UNIT["Unit (many, fast)<br/>JUnit 5 + Mockito – business rules · Vitest – Angular services, guards, forms, components"]
    E2E --- WEB --- UNIT
```

| Layer | Backend | Frontend |
|---|---|---|
| Unit | Services with mocked repositories; pure utilities; real JWT round trip | Services with `HttpTestingController`; validators; utilities |
| Component / web | Controllers with `@WebMvcTest` + the real `SecurityConfig` | Components rendered with `TestBed` (login, form, dashboard, shared) |
| Integration | `@SpringBootTest` + Testcontainers PostgreSQL | — (Playwright e2e is a future improvement) |

## 2. Running the tests

```bash
# ---- Backend (Gradle wrapper) ----
cd backend
./gradlew test                          # all tests – Docker must be running (Testcontainers)
./gradlew unitTest                      # only tests that do not need Docker (excludes @Tag("integration"))
./gradlew test --tests "*ServiceTest"   # one group
./gradlew test --tests "com.medicore.service.AppointmentServiceTest"
# HTML report: backend/build/reports/tests/test/index.html

# ---- Frontend (Angular + Vitest) ----
cd frontend
npm run test:ci                         # single run (CI)
npm test                                # watch mode while developing
```

## 3. Results

| Suite | Executed? | Result |
|---|---|---|
| Frontend – 12 spec files | ✅ yes, in the build environment | **62 passed, 0 failed** (Vitest 5.1, ~3 s) |
| Frontend mutation check | ✅ yes | Deliberately broke the interceptor header and the phone validator → **2 tests failed as expected**, then the code was restored |
| Database constraints (SQL) | ✅ yes, on PostgreSQL 16 via `psql` | All checks behaved as designed (see DATABASE_DOCUMENTATION.md §7) |
| Backend – 12 test classes | ❌ **not executed** | The build environment could not download Java dependencies (Maven Central blocked) and had no Docker. Run `./gradlew test` locally; CI runs it on every push. |

Expected backend output when it runs (the names come from `@DisplayName`):
```
AppointmentServiceTest > booking a new appointment > doctor already booked at that time → 409 Conflict … PASSED
…
BUILD SUCCESSFUL
```

## 4. Backend tests – what each one proves

### Unit tests (JUnit 5 + Mockito, no Spring context, milliseconds)

| Class | What it verifies |
|---|---|
| `AppointmentServiceTest` | Free slot → saved as SCHEDULED with end time = start + consultation length, and audited. Doctor overlap → 409 and **nothing saved**. Patient overlap → 409. **Concurrent booking**: repository throws `DataIntegrityViolationException` → translated to 409, no audit. Past time, non-working day (Saturday), before opening, ending after closing, misaligned slot (09:15) → 400. Status: cancel stores reason; COMPLETED is terminal; cannot complete before start; a patient cannot cancel someone else's appointment (403) but can cancel their own; delete only when CANCELLED. |
| `PatientServiceTest` | Create saves, upper-cases postcode, returns `MCP-000042`, computes age from a **fixed clock**, audits. Duplicate email → 409. Email used by *another* patient on update → 409. Unknown id → 404. Delete blocked by upcoming appointments. Delete is **soft** (sets `deletedAt`, never calls `delete`). |
| `DoctorServiceTest` | Free slots exclude past and booked times. No slots on non-working days. Inverted hours rejected. A doctor cannot edit another doctor's availability (403) but can edit their own. |
| `AuthServiceTest` | Uses a **real BCrypt encoder**. Correct login → token + roles + `lastLoginAt`. Wrong password and unknown email → same generic message. Deactivated → `DisabledException`. Register stores a BCrypt hash (not the password), PATIENT role, linked patient record. Existing patient email → 409 (no account takeover). |
| `JwtTokenServiceTest` | Uses the **real Nimbus encoder/decoder**. Issued token decodes with the right claims. A payload edited to escalate PATIENT → ADMIN is rejected. A token signed with another key is rejected. A secret shorter than 32 bytes is refused. |
| `PaginationUtilsTest` | Page size clamped to 100, negative page fixed, allowed sort applied, unknown sort (`passwordHash`) ignored. |
| `PhoneNumberValidatorTest` | Parameterised: realistic UK and international formats accepted; letters, too few or too many digits and symbols rejected; empty values left to `@NotBlank`. |

Why a fixed `Clock`? Business rules depend on "now". Injecting `Clock.fixed(...)` makes tests deterministic, so the same date is used on any day the suite runs.

### Web-layer tests (`@WebMvcTest` + MockMvc + the real security config)

| Class | What it verifies |
|---|---|
| `PatientControllerTest` | No token → 401 with JSON body. RECEPTIONIST lists → 200 with page JSON. PATIENT lists → 403, service never called. Invalid body → 400 with a `fieldErrors` entry for each bad field. Create → 201 + `Location`. DOCTOR create → 403. RECEPTIONIST delete → 403. Safeguard message passed through as 400. ADMIN delete → 204. Unknown id → 404. `/patients/abc` → 400, not 500. |
| `AppointmentControllerTest` | Booking → 201. Slot taken → 409 with readable message. PATIENT booking → 403. Missing reason → 400 on field `reason`. Unknown status enum → 400. |
| `AuthControllerTest` | Login is public and never echoes a password/hash. Bad credentials → 401. Malformed email → 400. `/me` without token → 401. Garbage bearer token → 401. |

`jwt()` from `spring-security-test` attaches an already-authenticated JWT with chosen roles, so no real token is needed.

### Integration tests (Testcontainers, tagged `integration`)

| Class | What it verifies |
|---|---|
| `DatabaseIT` | Flyway V1–V3 applied; four roles exist; Specification search is case-insensitive; **the EXCLUDE constraint rejects an overlap even when the service is bypassed**; the overlap JPQL query finds clashes, ignores the appointment itself and allows adjacent slots. Also proves Hibernate's mapping matches the schema (`ddl-auto: validate` would fail the context otherwise). |
| `ApiFlowIT` | Real login with the demo admin → `/me` → dashboard. Wrong password → 401. PATIENT token: patient list 403, appointment list returns **only Olivia's** rows. DOCTOR delete → 403. Booking twice → 201 then 409. **Two threads booking the same slot at the same instant → exactly one 201 and one 409.** |

## 5. Frontend tests – what each one proves

| Spec | What it verifies |
|---|---|
| `auth.service.spec.ts` | Starts logged out. Login POSTs credentials and stores the session (signal + localStorage). Failed login stays logged out. Expired stored session ignored on startup. Logout clears everything and navigates to `/login`. Patients' home route is `/appointments`. |
| `patient.service.spec.ts` | Empty filters are **omitted** from the query string; paging params sent; POST body; DELETE URL; history sub-resource. |
| `appointment.service.spec.ts` | PATCH `/status` body; date/status filters; null `doctorId` omitted; a 409 reaches the subscriber. |
| `auth.interceptor.spec.ts` | Adds `Bearer` to `/api` calls only (never to third-party URLs); no header when logged out; 401 → logout + redirect with `reason=session-expired` while still passing the error on; a 401 from `/auth/login` does not redirect. |
| `guards.spec.ts` | `authGuard` redirects to `/login?returnUrl=…`; `roleGuard` allows listed roles, sends a patient from an admin page to `/appointments`, allows any role when none listed; `guestGuard` keeps logged-in users off the login page. |
| `login.spec.ts` | Real template: invalid on start; email format error; invalid submit shows messages and makes **no** API call; valid submit calls the service and navigates; server error message displayed. |
| `patient-form.spec.ts` | Required fields; future DOB, bad email and bad phone rejected; invalid form not submitted and fields marked touched; valid submit trims text, converts blanks to `null` and the date to `yyyy-MM-dd`, then navigates. |
| `dashboard.spec.ts` | Stat cards show exactly the API values; seven chart bars; error state with message; greeting uses the user's name. |
| `shared-components.spec.ts` | `StatusChip` label and CSS class; `BarChart` scaling and accessible label; `HasRoleDirective` hides/shows reactively when the role signal changes. |
| `medicore.validators.spec.ts` | Phone, past-date, password, GMC and the cross-field time-range validator. |
| `date.utils.spec.ts`, `error.utils.spec.ts` | No UTC off-by-one-day bug; ApiError messages and field errors shown; status 0 = connectivity. |

## 6. Test data

- Backend unit tests: `com.medicore.support.TestData`. Fixed clock **Thursday 12 Nov 2026 10:00 Europe/London**, doctor Mon–Fri 09:00–17:00 with 30-minute slots, patient "Olivia Bennett".
- Integration tests: the synthetic Flyway V3 data (demo password `MediCore@2026`) plus rows created with far-future dates so tests never collide.
- Frontend: `src/app/testing/test-data.ts`.

All names, emails (`example.com`, `medicore.example`) and phone numbers (Ofcom drama range `07700 900xxx`) are fictional.

## 7. Writing a new test – checklist

1. Name it after the behaviour: `deleteBlockedByUpcomingAppointments`, with `@DisplayName` in plain English.
2. Arrange → Act → Assert, one behaviour per test.
3. Test the unhappy paths (400/401/403/404/409) as carefully as the happy one.
4. Use a fixed `Clock` for anything time-related.
5. Prove a new test can fail: break the code briefly and watch it go red.
