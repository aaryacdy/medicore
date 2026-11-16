# Contributing to MediCore

## Workflow
1. Create a branch from `main`: `feature/<short-name>`, `fix/<short-name>` or `docs/<short-name>`.
2. Make small, focused commits using **Conventional Commits**:
   - `feat(appointments): allow patients to cancel online`
   - `fix(auth): return 401 for disabled accounts`
   - `test(patients): cover soft-delete safeguard`
   - `docs: explain token storage trade-off`
3. Run the checks locally (below) before pushing.
4. Open a pull request. CI must be green before merging.

## Local checks
```bash
cd backend  && ./gradlew build          # compile + all tests (Docker running)
cd frontend && npm run test:ci && npm run build:prod
```

## Code style

**Java / Spring**
- Constructor injection only (no field `@Autowired`).
- Controllers stay thin. Business rules live in services, and data access in repositories.
- Never return entities from controllers: add or extend a DTO `record` and a mapper.
- Every endpoint declares its roles with `@PreAuthorize`. Data ownership is checked in the service.
- Throw domain exceptions (`ResourceNotFoundException`, `ConflictException`, `BusinessRuleException`). Don't build error responses in controllers.
- Use the injected `Clock` for "now".
- Schema changes go in a **new** Flyway migration (`V4__…`). Never edit an applied one.

**Angular / TypeScript**
- Standalone components with `ChangeDetectionStrategy.OnPush`.
- State in `signal()`/`computed()`. RxJS for streams (HTTP, input events). Use `takeUntilDestroyed()` for manual subscriptions.
- Use `inject()` instead of constructor parameters, for consistency.
- One HTTP service per API resource. Components never build URLs.
- Use new control flow (`@if`, `@for` with `track`).
- Every form control has a visible label and an error message; every icon-only button has an `aria-label`.

**Tests**
- New behaviour needs tests: unit tests for rules, a web or component test for the contract.
- Name tests after behaviour; cover the unhappy paths.

**Data**
- Synthetic data only: `example.com` / `medicore.example` emails, `07700 900xxx` phone numbers.
- Never log passwords, tokens or personal data. Never add clinical data fields without a privacy review.

## Pull request checklist
- [ ] Tests added/updated and passing locally
- [ ] No secrets, real personal data or debugging leftovers committed
- [ ] API change? `API_DOCUMENTATION.md` + Postman collection updated
- [ ] Schema change? New Flyway migration + `DATABASE_DOCUMENTATION.md` updated
- [ ] UI change? Screenshot attached to the PR
