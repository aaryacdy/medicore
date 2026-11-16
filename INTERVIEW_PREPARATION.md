# UK Full Stack Java Engineer – Interview Preparation (MediCore)

How to use this: read a section aloud, close the file, and answer from memory. Questions marked **[MediCore]** are about your own project. Interviewers *will* ask them, so know where the code is.

---

## Part A – Talking about the project

### A1. Three-minute introduction (script)

> "MediCore is a healthcare management system I built end to end to deepen my full-stack skills. Clinic staff use it to manage patients, doctors and appointments, and patients can see their own bookings.
>
> The backend is **Spring Boot 4.1 on Java 21**, built with Gradle Kotlin DSL. It's a **modular monolith** with controller, service and repository layers, DTOs instead of exposing entities, and a global exception handler that returns one consistent error format. Data lives in **PostgreSQL**, and the schema is managed by **Flyway** migrations.
>
> Security is **stateless JWT** using Spring Security's resource-server support, passwords hashed with **BCrypt**, and four roles: admin, receptionist, doctor and patient. Every endpoint has a `@PreAuthorize` rule, and the services also check *ownership*, so a doctor only ever sees their own appointments even if they change the URL.
>
> The part I'm proudest of is **double-booking prevention**. The service checks for overlaps to give a friendly message, but two receptionists clicking at the same moment could both pass that check. So I added a PostgreSQL **EXCLUDE constraint** on the doctor and the appointment's time range. The database rejects the second insert, and I translate that into a 409. I have an integration test that fires two simultaneous requests and asserts exactly one 201 and one 409.
>
> The frontend is **Angular 22**: standalone components, signals for state, RxJS for streams such as search-as-you-type and the live free-slot picker, reactive forms with custom validators, a functional interceptor that adds the token, and route guards. It uses Angular Material and works on mobile.
>
> Testing covers JUnit 5 and Mockito for business rules, MockMvc for the HTTP and security contract, Testcontainers against real PostgreSQL, and 62 Vitest tests on the frontend. Everything runs with one `docker compose up`, and GitHub Actions builds and tests both halves on every push.
>
> If I took it further, I'd add refresh tokens in an httpOnly cookie, patient self-booking and reminder emails."

### A2. Ten-minute technical presentation (outline + talking points)

| Min | Slide | Say |
|---|---|---|
| 0–1 | **Problem & scope** | Small clinic, 4 roles, 5 modules. Synthetic data only. Deliberately not microservices. |
| 1–2 | **Architecture diagram** (README §3) | Browser → nginx → Spring Boot → PostgreSQL. One origin, so no CORS in production. Stateless API, so it scales horizontally. |
| 2–3 | **Backend layers** | Thin controllers, services own transactions and rules, Spring Data repositories plus Specifications for dynamic filters, records as DTOs, hand-written mappers. |
| 3–4 | **Data model** (ER diagram) | Optional one-to-one user↔patient/doctor, element collection for working days, soft delete with partial unique indexes, optimistic locking, audit table without FKs. |
| 4–5.5 | **Concurrency deep dive** | Show the EXCLUDE constraint, `saveAndFlush` + catch, and the `ApiFlowIT` concurrent test. Compare with `SERIALIZABLE`, `FOR UPDATE` and a unique index. |
| 5.5–6.5 | **Security** | Login flow, BCrypt, timing-safe unknown-user path, JWT claims (no PHI), `@PreAuthorize` + ownership, CORS/CSRF reasoning, localStorage trade-off. |
| 6.5–8 | **Angular** | Signals vs RxJS split, interceptor, guards, reactive forms with a cross-field validator, `switchMap` slot loading, zoneless, lazy routes. Live demo: book an appointment and show the 409. |
| 8–9 | **Testing & CI** | Pyramid, fixed `Clock`, MockMvc with the real security config, Testcontainers, the frontend mutation check, the GitHub Actions jobs. |
| 9–10 | **Trade-offs & next steps** | Token revocation, refresh tokens, per-doctor dashboard, e2e tests, observability, what changes for real NHS data (DPIA, DSPT, DCB0129). |

### A3. Explaining the main areas (short answers)

- **Architecture:** a layered modular monolith; why it suits a small domain; how to extract a module later (packages already separated, outbox for events).
- **Database:** normalised tables; `doctor_working_days` instead of a CSV column; `RESTRICT` FKs + soft delete keep history; partial unique indexes; EXCLUDE constraint; indexes chosen from real query patterns.
- **Security:** authentication (BCrypt + JWT) vs authorisation (roles + ownership); the backend is the authority; data minimisation; audit log; what is *not* done yet (revocation, MFA).
- **Testing:** rules in fast unit tests, the HTTP contract in MockMvc, the DB-specific behaviour (constraints, Flyway, mapping) only provable against real PostgreSQL.

---

## Part B – 40 Angular questions

1. **What is a component?** A TypeScript class plus template plus styles that controls part of the screen. It is declared with `@Component` (selector, imports, template). MediCore's `StatCard` is a small presentational component.
2. **What are standalone components?** Components that list their own dependencies in `imports` and need no NgModule. This is the default since Angular 17. MediCore has no NgModules and bootstraps with `bootstrapApplication`.
3. **NgModule vs standalone?** NgModules grouped declarations and providers and made dependencies implicit. Standalone makes them explicit per component, with less boilerplate and simpler lazy loading. You still meet NgModules in legacy apps.
4. **Explain data binding types.** Interpolation `{{ }}`, property `[x]`, event `(x)`, two-way `[(x)]` (banana-in-a-box), plus attribute/class/style bindings.
5. **What is dependency injection in Angular?** The framework creates and supplies dependencies. A service declares `providedIn: 'root'` and consumers call `inject(Service)`. It is hierarchical: providers can be overridden per component or route.
6. **`inject()` vs constructor injection?** Both work. `inject()` also works in functions (guards, interceptors) and field initialisers, and avoids long constructors. MediCore uses `inject()` consistently.
7. **What does `providedIn: 'root'` do?** Registers a tree-shakable application-wide singleton, like a Spring singleton bean.
8. **What are signals?** Reactive values: `signal()` (writable), `computed()` (derived, cached), `effect()` (side effects). Reading a signal in a template makes Angular update only what depends on it.
9. **Signals vs RxJS?** Signals hold *current state* synchronously; RxJS models *streams of events over time* with powerful operators and cancellation. MediCore uses RxJS for HTTP and input streams and signals for UI state, with `toSignal` as the bridge.
10. **What is zoneless change detection?** No zone.js monkey-patching. Angular re-renders when signals change or template events fire. It is the default for new apps since Angular 21. Consequence: keep state in signals, not plain fields updated in callbacks.
11. **What is `OnPush`?** The component is checked only when its inputs change, a template event fires, or a signal it reads changes. It is cheaper and more predictable. MediCore uses it everywhere.
12. **What is an Observable?** A lazy stream of 0..n values. Nothing runs until `subscribe()`. HttpClient observables emit once and complete.
13. **Observable vs Promise?** Promises are eager, single-value and not cancellable. Observables are lazy, multi-value and cancellable (unsubscribe) with operators.
14. **`switchMap` vs `mergeMap` vs `concatMap` vs `exhaustMap`?** switchMap cancels the previous inner observable (search, slots). mergeMap runs all in parallel. concatMap queues in order. exhaustMap ignores new values while one is running (prevents double-submit).
15. **How do you avoid memory leaks with subscriptions?** `takeUntilDestroyed()`, the async pipe, `toSignal()`, or observables that complete (HTTP). MediCore uses `takeUntilDestroyed()` for `valueChanges`.
16. **What does `debounceTime` do?** Emits only after the source has been silent for N ms. It is used on the patient search box to avoid a request per keystroke.
17. **What is a Subject / BehaviorSubject?** Observables you can push values into. A BehaviorSubject keeps a current value. Signals now cover many "store current state" uses that BehaviorSubject used to fill.
18. **Reactive vs template-driven forms?** Reactive: the model is in TypeScript, typed, testable and good for complex validation (MediCore). Template-driven: the model is implied by `ngModel` in the template, which suits simple forms.
19. **How do you write a custom validator?** A function `(control) => ValidationErrors | null`, for example `phoneNumber` in `medicore.validators.ts`.
20. **Cross-field validation?** Put the validator on the FormGroup and compare child controls, as `timeRangeValidator` does in the doctor form.
21. **`setValue` vs `patchValue`?** `setValue` requires every control; `patchValue` updates only the given ones (used to fill the edit form).
22. **Async validators?** Return an Observable/Promise of errors, for example checking email availability on the server. Debounce them, and remember they run after the sync validators pass.
23. **How does routing work?** A `Routes` array maps paths to components. `<router-outlet>` renders the match. `routerLink` and `Router.navigate` change routes.
24. **Lazy loading?** `loadComponent: () => import(...)` splits code into chunks downloaded on first visit. Every MediCore page is lazy.
25. **What are route guards?** Functions run before navigation (`CanActivateFn`, `CanActivateChildFn`, `CanDeactivateFn`, `CanMatchFn`) that return true/false/UrlTree. MediCore has `authGuard`, `roleGuard` and `guestGuard`.
26. **Are guards security?** No. They improve UX only, because anyone can call the API directly. The backend must authorise every request.
27. **How do you read route parameters?** `withComponentInputBinding()` + `input()` (MediCore), or `ActivatedRoute.paramMap`.
28. **What is an HTTP interceptor?** A function in the HttpClient pipeline that can modify requests and responses. MediCore's adds the JWT and handles 401.
29. **Why clone the request in an interceptor?** HttpRequest is immutable, so `req.clone({ setHeaders })` returns a modified copy.
30. **How does Angular talk to Spring Boot?** HttpClient → JSON over HTTP → typed interfaces that mirror the Java DTOs. A dev proxy or nginx keeps a single origin, and an interceptor adds auth.
31. **How do you handle HTTP errors?** `error` callback / `catchError`; read `HttpErrorResponse.status` and the backend body; central 401 handling in the interceptor; user-friendly messages (`errorMessage()`).
32. **Component communication options?** `input()`/`output()`, content projection, shared services with signals, router params, dialog data.
33. **What is content projection?** `<ng-content />` places parent-provided markup inside a component. `PageHeader` uses it for action buttons.
34. **Structural vs attribute directives?** Structural directives add or remove DOM (`*appHasRole`, `@if`); attribute directives change an element's behaviour or appearance (`routerLinkActive`).
35. **What does `track` do in `@for`?** Gives each item an identity so Angular reuses DOM nodes when the list changes.
36. **What is a pipe? Pure vs impure?** A template transformer (`date`, `shortTime`). A pure pipe recalculates only when its input reference changes; an impure pipe runs on every check (avoid).
37. **How do you test a service that uses HttpClient?** `provideHttpClient()` + `provideHttpClientTesting()`, then `HttpTestingController.expectOne(url)`, assert method/body/params, `flush()` a response, and `verify()` in afterEach.
38. **How do you test a component?** `TestBed.configureTestingModule({ imports: [Comp], providers: [fakes] })`, `createComponent`, interact with the DOM, `await fixture.whenStable()`, assert the rendered output.
39. **Performance techniques?** OnPush/signals, lazy routes, `track`, pure pipes, `computed`, debouncing, server-side pagination, `@defer` blocks, image optimisation, bundle budgets.
40. **[MediCore] How does the booking form load free slots?** `combineLatest` of doctor and date `valueChanges` → `switchMap` to `GET /doctors/{id}/available-slots` (cancelling stale requests) → result stored in a signal → slot buttons rendered. After a 409 the slots are refreshed.

## Part C – 40 Java & Spring Boot questions

1. **What does `@SpringBootApplication` do?** Combines `@Configuration`, `@EnableAutoConfiguration` and `@ComponentScan`.
2. **What is auto-configuration?** Conditional configuration activated by what is on the classpath and in properties. Boot 4 split it into many smaller modules (for example `spring-boot-webmvc`).
3. **What changed in Spring Boot 4?** Spring Framework 7, Jakarta EE 11, modular starters (`spring-boot-starter-webmvc`), per-technology test starters, Jackson 3, `@MockBean` removed in favour of `@MockitoBean`, and JSpecify null-safety annotations.
4. **Constructor vs field injection?** Constructor injection allows immutable fields, makes dependencies explicit, works without Spring in unit tests and fails fast. MediCore uses it everywhere.
5. **Bean scopes?** singleton (default), prototype, request, session, application.
6. **Controller vs RestController?** `@RestController` = `@Controller` + `@ResponseBody`: return values are serialised to JSON.
7. **How does `@Valid` work?** Bean Validation runs before the method. Failures throw `MethodArgumentNotValidException`, mapped to 400 with field errors by `GlobalExceptionHandler`.
8. **Custom validation constraint?** An annotation with `@Constraint(validatedBy=…)` plus a `ConstraintValidator`, as with `@ValidPhoneNumber`.
9. **`@ControllerAdvice` / `@RestControllerAdvice`?** Global exception handling. MediCore maps every exception type to one `ApiError` format.
10. **Why DTOs instead of entities?** Security (no accidental leaks such as `passwordHash`), a stable API contract, no lazy-loading serialisation problems, and validation separated from persistence.
11. **Records for DTOs?** Immutable, concise, with `equals`/`hashCode`/`toString`. MediCore overrides `toString` on login DTOs to mask passwords.
12. **What is JPA vs Hibernate vs Spring Data JPA?** JPA is the specification, Hibernate the implementation, and Spring Data JPA generates repositories on top of it.
13. **Derived query methods?** Spring Data parses method names, for example `findByEmailIgnoreCase` or `existsByPatientIdAndStatusAndAppointmentDateGreaterThanEqual`.
14. **When to use `@Query`?** For logic that is too complex for method names, such as MediCore's overlap check and per-day counts.
15. **What are Specifications?** Composable Criteria-API predicates for dynamic filters. MediCore combines `notDeleted()`, `matchesText(q)` and `hasGender(g)` only when present.
16. **What is the N+1 problem and how did you avoid it?** One query for the list plus one per row for relations. Fixed with `@EntityGraph(attributePaths={"patient","doctor"})` and `@BatchSize` on working days.
17. **Lazy vs eager fetching?** Lazy loads on first access (needs an open session); eager always loads. Default to LAZY for `@ManyToOne` and fetch what you need explicitly.
18. **What is open-in-view and why disable it?** It keeps the session open during view rendering, which hides lazy-loading problems and holds connections longer. MediCore sets it to `false` and maps to DTOs inside transactions.
19. **How does `@Transactional` work?** An AOP proxy starts or commits/rolls back. It rolls back on unchecked exceptions by default. Self-invocation bypasses the proxy.
20. **`readOnly = true`?** A hint: Hibernate skips dirty checking, and some drivers route to replicas. Used on MediCore query methods.
21. **Propagation levels?** REQUIRED (default, join or create), REQUIRES_NEW (suspend and create), and others. MediCore's audit uses REQUIRED so the audit entry rolls back with the change.
22. **Isolation levels?** READ_COMMITTED (Postgres default), REPEATABLE_READ, SERIALIZABLE. MediCore relies on the EXCLUDE constraint instead of SERIALIZABLE for booking.
23. **What is dirty checking?** Hibernate compares managed entities at flush and writes the changes, so `update()` in MediCore needs no `save()`.
24. **`save` vs `saveAndFlush`?** saveAndFlush forces SQL immediately, so constraint violations surface *inside* the try/catch in `AppointmentService`.
25. **Optimistic locking?** A `@Version` column is checked on update. A concurrent change causes `ObjectOptimisticLockingFailureException` → MediCore returns 409.
26. **Pessimistic locking?** `SELECT … FOR UPDATE` (`@Lock(PESSIMISTIC_WRITE)`). It is correct but serialises access, so use it when conflicts are frequent.
27. **How does Spring Security's filter chain work?** An ordered list of servlet filters. MediCore's `SecurityFilterChain` bean configures stateless sessions, CORS, URL rules, the bearer-token filter and JSON 401/403 handlers.
28. **Authentication vs authorisation?** Authentication: who are you (login, JWT verification). Authorisation: what may you do (`@PreAuthorize`, ownership checks).
29. **How is the JWT validated?** `NimbusJwtDecoder` with the HMAC key checks the signature, `exp`/`nbf` and `iss`. `JwtAuthenticationConverter` maps the `roles` claim to `ROLE_*` authorities.
30. **Why use the OAuth2 Resource Server instead of a custom filter?** Battle-tested parsing and validation, less code, standard error handling, and an easy switch to an external identity provider (Keycloak, Cognito, Entra ID).
31. **What is `@EnableMethodSecurity`?** It enables `@PreAuthorize`/`@PostAuthorize` expressions such as `hasAnyRole('ADMIN','RECEPTIONIST')`.
32. **Why BCrypt?** It is slow on purpose and salted, with an adjustable cost factor. Never use fast hashes (SHA-256) or encryption for passwords.
33. **How do you prevent user enumeration at login?** The same message and similar timing for unknown users (compare against a dummy BCrypt hash), as MediCore does.
34. **Why disable CSRF?** CSRF exploits automatically sent cookies. With bearer tokens in headers there is nothing automatic to exploit. With cookie auth, keep CSRF on.
35. **What is CORS?** A browser rule that lets a server allow cross-origin requests. Configured with an allow-list. It is not a security boundary for non-browser clients.
36. **`@ConfigurationProperties` vs `@Value`?** Type-safe, validated, grouped binding (`JwtProperties` record) vs single values.
37. **Profiles?** Environment-specific configuration (`application-dev.yml` etc.). MediCore's demo data only loads in `dev`/`demo`.
38. **Why inject a `Clock`?** It makes time-dependent logic testable (`Clock.fixed`) and allows an explicit time zone (Europe/London).
39. **What is Actuator?** Production endpoints (health, metrics, info). MediCore exposes only `health` for container health checks.
40. **Java 21 features you used or know?** Records, pattern matching for `instanceof` (`if (auth instanceof JwtAuthenticationToken jwt)`), switch expressions with arrows, text blocks (JPQL, test JSON), sealed classes, virtual threads (`spring.threads.virtual.enabled=true`).

## Part D – 20 PostgreSQL & SQL questions

1. **Primary key vs unique constraint?** Both are unique. A PK is also NOT NULL and the row's identity (one per table).
2. **What are foreign keys and `ON DELETE` options?** Referential integrity: CASCADE, SET NULL, RESTRICT/NO ACTION. MediCore uses RESTRICT for appointments (history must survive) and SET NULL for optional user links.
3. **What is normalisation?** Removing redundancy (1NF–3NF). For example, working days are a separate table rather than a comma-separated column.
4. **When would you denormalise?** For read-heavy reporting (materialised views, summary tables) when joins become a measured bottleneck.
5. **B-tree index – when does it help?** Equality and range lookups and sorting on leading columns. A `LIKE '%x%'` search cannot use it (use `pg_trgm` GIN instead).
6. **Composite index column order?** Put equality columns first, then range/sort. `(doctor_id, appointment_date)` serves "doctor X on date Y".
7. **What is a partial index?** An index with a WHERE clause. MediCore: email unique only `WHERE deleted_at IS NULL`.
8. **What is an expression index?** An index on `LOWER(email)` for case-insensitive uniqueness and lookups.
9. **What is an EXCLUDE constraint?** A generalised uniqueness check: no two rows may satisfy all the operators. MediCore: `doctor_id WITH =` and `tsrange WITH &&`.
10. **Why `btree_gist`?** GiST supports range overlap; the extension adds GiST support for scalar `=`, so both can be in one constraint.
11. **Range types?** `tsrange`, `daterange` and friends, with operators `&&` (overlap) and `@>` (contains). The default bounds `[)` mean adjacent slots don't overlap.
12. **ACID?** Atomicity, consistency, isolation, durability.
13. **Isolation anomalies?** Dirty read, non-repeatable read, phantom read, write skew. PostgreSQL's READ COMMITTED prevents dirty reads only.
14. **How does PostgreSQL implement MVCC?** Row versions with transaction IDs; readers don't block writers; VACUUM cleans old versions.
15. **`EXPLAIN ANALYZE`?** Shows the real plan and timings. Look for sequential scans on big tables, misestimates and nested loops over large sets.
16. **INNER vs LEFT JOIN?** INNER keeps only matches. LEFT keeps every left row with NULLs where there is no match.
17. **`GROUP BY` / `HAVING`?** Aggregate per group, then filter groups. Used for the dashboard's appointments per day.
18. **Window functions?** Calculations across related rows without collapsing them, for example `ROW_NUMBER() OVER (PARTITION BY doctor_id ORDER BY start_time)`.
19. **How do you manage schema changes?** Versioned migrations (Flyway) in source control, never edited after applying, with backward-compatible steps for zero-downtime deploys (expand, then contract).
20. **SQL injection – how is MediCore protected?** All queries are parameterised (Spring Data/JPA bind parameters), and sorting uses a whitelist (`PaginationUtils`), never string concatenation.

## Part E – 20 REST API questions

1. **What makes an API RESTful?** Resources identified by URLs, standard HTTP methods, stateless requests and representations (JSON).
2. **PUT vs PATCH?** PUT replaces the whole resource (idempotent). PATCH is a partial change, as in MediCore's `/status` and `/availability`.
3. **Idempotency?** Repeating the request has the same effect. GET/PUT/DELETE are idempotent; POST is not (use idempotency keys for payments).
4. **Which status code for create?** 201 Created + `Location` header, as MediCore does.
5. **400 vs 422?** Both mean "client sent bad data". MediCore uses 400 for validation and business rules for simplicity. Some APIs reserve 422 for semantically invalid content.
6. **401 vs 403?** 401: not authenticated (missing or bad token). 403: authenticated but not allowed.
7. **When 409?** A conflict with current state: duplicates, double booking, optimistic-lock failures.
8. **How do you design pagination?** `page`/`size`/`sort` with a max size and a stable response envelope. Use keyset/cursor pagination for very large or fast-changing data.
9. **Why not return Spring's `Page` directly?** Its JSON shape is an implementation detail; MediCore's `PageResponse` is an explicit contract.
10. **How do you version an API?** URL (`/api/v1`), header or media type. Spring Framework 7 adds first-class API versioning support.
11. **Sub-resources?** `/patients/{id}/appointments` expresses ownership and hierarchy.
12. **Filtering and sorting securely?** Validate inputs, whitelist sort fields, cap page sizes.
13. **Consistent error format?** One schema for every error (MediCore's `ApiError`). RFC 9457 Problem Details is the standard alternative.
14. **Statelessness and JWT?** The server keeps no session, so any instance can serve any request. The cost is harder revocation.
15. **HATEOAS?** Responses include links to next actions. It is rarely used in internal SPAs, and MediCore skips it for simplicity.
16. **How do you document an API?** OpenAPI generated from code (springdoc → Swagger UI), plus examples and a Postman collection.
17. **Caching?** `Cache-Control`, ETags / `If-None-Match`. In MediCore, static assets are cached and API data is not cached by the browser.
18. **Rate limiting?** Protects login from brute force: a gateway, Bucket4j or nginx `limit_req`. It is a future improvement for MediCore.
19. **Long-running operations?** Return 202 Accepted + a status resource, or use async messaging.
20. **[MediCore] Why is cancel a PATCH on status rather than DELETE?** Cancelling is a state transition that keeps the record for history. DELETE is reserved for the admin-only permanent removal of already-cancelled rows.

## Part F – 20 testing questions

1. **What is the test pyramid?** Many fast unit tests, fewer integration tests, very few end-to-end tests.
2. **Unit vs integration test?** A unit test isolates one class with test doubles; an integration test checks several real parts together (Spring context + DB).
3. **Mock vs stub vs spy vs fake?** A stub returns canned answers, a mock also verifies interactions, a spy wraps a real object, and a fake is a working lightweight implementation (such as the fake AuthService in the guard tests).
4. **Mockito strict stubs?** `MockitoExtension` fails on unused stubs, which keeps tests honest.
5. **What does `@WebMvcTest` load?** Only the web layer (controllers, advice, filters). MediCore imports its real `SecurityConfig` so 401/403 rules are tested too.
6. **`@MockitoBean` vs `@Mock`?** `@MockitoBean` replaces a bean *in the Spring context*; `@Mock` is plain Mockito without Spring.
7. **Why Testcontainers instead of H2?** H2 does not behave like PostgreSQL (no EXCLUDE constraints, range types or partial indexes in the same way). Testcontainers tests the real thing.
8. **How do you test time-dependent logic?** Inject a `Clock` and use `Clock.fixed` in tests.
9. **How do you test concurrency?** Start two threads with a `CountDownLatch` and assert the outcome set (`ApiFlowIT`: exactly one 201 and one 409).
10. **What is a parameterised test?** One test method, many inputs (`@ParameterizedTest` + `@ValueSource`, or Vitest `it.each`).
11. **How do you test security rules?** MockMvc with `jwt().authorities(...)` for each role, asserting 401/403/200.
12. **How do you test validation?** Send invalid bodies and assert 400 plus field names; frontend: set control values and assert `hasError`.
13. **Code coverage – is 100% the goal?** No. Coverage shows what is *not* tested, not what is tested well. Focus on behaviour and risk.
14. **Mutation testing?** Change the code and check that tests fail. MediCore's frontend tests were checked by deliberately breaking two functions (PIT does this for Java).
15. **Flaky tests – causes and fixes?** Time, order, shared state, async waits, network. Fix with fixed clocks, isolated data, deterministic waits and Testcontainers.
16. **TDD?** Red → green → refactor. It is useful for rule-heavy code such as booking validation.
17. **How do you test an Angular HTTP service?** `HttpTestingController`: expectOne, assert the request, flush, `verify()`.
18. **How do you test an interceptor?** Register it with `withInterceptors`, make requests through HttpClient and assert headers and error handling.
19. **What would you add as E2E tests?** Playwright: login per role, book → conflict, cancel, run in CI against `docker compose`.
20. **[MediCore] Which test gives you the most confidence and why?** `ApiFlowIT.concurrentDoubleBooking`, because it exercises security, validation, the service, Hibernate and the PostgreSQL constraint together under real concurrency.

## Part G – 20 system design questions

1. **Monolith vs microservices for MediCore?** Monolith: small domain, one team, ACID transactions, simple operations. Microservices pay off with many teams and independent scaling needs.
2. **How would you scale MediCore to 500 clinics?** Stateless API replicas behind a load balancer; RDS with read replicas; caching of directory data; per-clinic tenancy (`clinic_id` + row-level security or schema per tenant); async notifications.
3. **Multi-tenancy options?** Shared schema + tenant column (cheap; needs strict filtering or RLS), schema per tenant, or database per tenant (strongest isolation, most cost).
4. **How to add appointment reminders?** A scheduled job or event (outbox table → queue → worker) sends email/SMS through a provider. It must be idempotent and retried with backoff.
5. **What is the outbox pattern?** Write the event to a table in the same transaction as the business change, and a relay publishes it. This avoids "saved but message lost".
6. **How do you guarantee no double booking in a distributed system?** One authoritative store with a constraint or conditional write, or a single-writer partition per doctor. Avoid relying on distributed locks alone.
7. **Caching strategy?** Cache-aside for read-mostly data (doctor directory) with short TTLs and explicit eviction on update. Never cache per-patient data in shared caches without care.
8. **Token revocation design?** Short access tokens (5–15 min) + refresh tokens (httpOnly cookie, rotation, stored server-side for revocation) or a deny-list of token IDs.
9. **How would you integrate NHS login or SSO?** Make MediCore an OIDC resource server for the identity provider's tokens. The existing resource-server setup only needs the issuer URI/JWKs instead of an HMAC secret.
10. **Observability?** Structured logs with correlation IDs, RED metrics (rate, errors, duration), traces (OpenTelemetry), and alerts on the 5xx rate and booking-conflict spikes.
11. **High availability for the DB?** Multi-AZ RDS, automated backups, point-in-time recovery, tested restores.
12. **Zero-downtime deployments?** Rolling/blue-green with health checks; backward-compatible migrations (expand → migrate → contract).
13. **Handling sensitive health data (UK)?** UK GDPR special-category data: DPIA, minimisation, encryption in transit and at rest, access logging, retention policy, UK hosting, NHS DSPT, clinical safety standards DCB0129/0160.
14. **Rate limiting the login endpoint?** Per-IP and per-account limits, exponential backoff, account lockout with care (it can itself be abused), CAPTCHA after N failures.
15. **Search at scale?** `pg_trgm` indexes first; then OpenSearch/Elasticsearch fed by change-data-capture if needed.
16. **Reporting without hurting OLTP?** Read replica, materialised views refreshed periodically, or a separate warehouse.
17. **File uploads (e.g. referral letters)?** Pre-signed S3 URLs, virus scanning, metadata in Postgres, encryption, strict access control.
18. **API gateway – needed?** Useful for many services (auth, rate limits, routing). For one service, nginx/ALB is enough.
19. **Event-driven vs synchronous calls?** Synchronous when the user needs the result now (booking). Events for side effects (notifications, analytics) to decouple and absorb spikes.
20. **[MediCore] What would you change first for production?** Refresh tokens + revocation, rate limiting, structured logging/metrics, backups and restore drills, then a privacy and clinical-safety assessment before any real data.

---

## Part H – Common follow-up questions (with answers)

- **"Why not just use a unique index for double booking?"** It only blocks identical start times. Overlapping ranges (10:00–10:30 vs 10:15–10:45) need range overlap, which is what EXCLUDE provides.
- **"What happens if the EXCLUDE constraint fires?"** PostgreSQL raises SQLState 23P01. Hibernate wraps it, Spring translates it to `DataIntegrityViolationException`, and the service converts that into `ConflictException` → 409 with a readable message.
- **"Where is the token stored, and is that safe?"** In localStorage, which is simple but readable by XSS. Mitigations: Angular's escaping, a strict CSP, no `innerHTML`. The production upgrade is an in-memory access token plus a refresh token in an httpOnly SameSite cookie.
- **"How does a doctor only see their appointments?"** The service overrides the `doctorId` filter with the caller's own doctor id based on the verified JWT `uid`. It is not trusted from the request.
- **"What if a user is deactivated while logged in?"** Login is blocked immediately, but an existing token works until expiry (60 min). Fix: short tokens + refresh, or check `active` per request (cached).
- **"Why hand-written mappers rather than MapStruct?"** There are few DTOs, it is explicit and debuggable, and there is no annotation-processor setup. MapStruct is worth it with many DTOs.
- **"Why signals if you already know RxJS?"** Zoneless Angular renders from signals; signals are simpler for state and templates. RxJS stays for streams.
- **"How would you add patient self-booking?"** Reuse `available-slots`; allow PATIENT on POST but force `patientId` = their own; add rate limits and a max number of future bookings.

## Part I – Real-world scenarios

| Scenario | Good answer |
|---|---|
| Two receptionists book the same slot at the same moment | The DB constraint guarantees one wins; the other gets a 409 and the UI refreshes the slots. |
| A doctor changes working hours while appointments exist | Existing appointments are kept (they were valid when booked). Show them as "outside hours" and let reception reschedule. |
| Reception deletes a patient by mistake | Soft delete, so a support/admin restore (clear `deleted_at`) is possible, and the audit log shows who did it. |
| The API is slow on the patient list | Check `EXPLAIN ANALYZE`, add `pg_trgm` for contains-search, verify pagination, check for N+1. |
| The JWT secret leaked | Rotate it (all tokens become invalid), investigate audit logs, move the secret to a manager with access controls. |
| A patient requests their data (Subject Access Request) | Export their patient record and appointments; the audit log shows access history. |

## Part J – Architectural trade-offs summary

| Decision | Benefit | Cost |
|---|---|---|
| Modular monolith | Simplicity, ACID transactions | Scales and deploys as one unit |
| Stateless JWT | Horizontal scaling, no session store | Revocation is hard |
| localStorage token | Simple, no CSRF | XSS exposure |
| DB constraint for booking | Race-proof, simple | PostgreSQL-specific |
| Soft delete | History preserved, recoverable | Every query must filter, unique indexes need conditions |
| Flyway owns the schema | Reviewed, versioned changes | Must write SQL by hand |
| Hand-written mappers | Explicit, debuggable | More boilerplate |
| No chart library | Small bundle | Fewer chart features |

## Part K – Potential improvements (say these confidently)

1. Refresh tokens + httpOnly cookie + revocation.
2. Login rate limiting and MFA for staff.
3. Patient self-booking and email/SMS reminders (outbox + worker).
4. Doctor leave/holiday calendar and per-doctor dashboard.
5. Playwright E2E tests in CI; PIT mutation testing for Java.
6. OpenAPI-generated TypeScript client.
7. Observability: JSON logs, Micrometer/Prometheus, OpenTelemetry.
8. `pg_trgm` search indexes; keyset pagination for big lists.
9. Infrastructure as code (Terraform) for the AWS deployment.
10. A privacy (DPIA) and clinical-safety review before any real data.
