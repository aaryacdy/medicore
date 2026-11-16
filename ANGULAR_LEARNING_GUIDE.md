# Angular Learning Guide – through the MediCore code

Written for a **Java / Spring Boot developer learning Angular**. Every concept points to a real file in `frontend/src/app`, with a Spring comparison where one helps.

> Versions: Angular 22, TypeScript 6, RxJS 7.8, Vitest 5. New Angular apps are **standalone** (no NgModules) and **zoneless** (no zone.js). Both matter below.

---

## 0. Mental model: Spring ⇄ Angular

| Spring Boot | Angular | MediCore example |
|---|---|---|
| `@Configuration` beans | `ApplicationConfig.providers` | `app.config.ts` |
| `@Service` singleton | `@Injectable({ providedIn: 'root' })` | `services/patient.service.ts` |
| Constructor injection | `inject()` | `private readonly http = inject(HttpClient)` |
| `@RestController` + `@RequestMapping` | Component + route | `features/patients/patient-list` + `app.routes.ts` |
| DTO record | TypeScript `interface` | `models/patient.model.ts` |
| Bean Validation | Reactive Forms validators | `shared/validators/medicore.validators.ts` |
| Servlet filter / HandlerInterceptor | `HttpInterceptorFn` | `interceptors/auth.interceptor.ts` |
| Spring Security URL rules | Route guards (UX only!) | `guards/auth.guard.ts` |
| `CompletableFuture` | `Observable` (but lazy, many values, cancellable) | every `*.service.ts` |
| `RestTemplate` / `RestClient` | `HttpClient` | services |
| JUnit + MockMvc | Vitest + TestBed + HttpTestingController | `*.spec.ts` |

## 1. Components

A component is a TypeScript class (state + behaviour) plus an HTML template plus styles. Example: `shared/components/stat-card/stat-card.ts`:

```ts
@Component({
  selector: 'app-stat-card',              // used as <app-stat-card> in other templates
  imports: [MatIconModule],               // what THIS template uses
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `… {{ label() }} … {{ value() }} …`,
})
export class StatCard {
  readonly label = input.required<string>();
  readonly value = input.required<number | string>();
}
```
Used in `features/dashboard/dashboard.html`:
```html
<app-stat-card label="Total patients" [value]="s.totalPatients" icon="groups" tone="blue" />
```

**File naming:** Angular's current style guide drops the `.component` suffix (`stat-card.ts`, class `StatCard`). MediCore follows that for components and keeps `.service.ts` for services for clarity.

**Lifecycle:** the constructor runs first, and inputs are **not** set yet. `ngOnInit()` runs once inputs are available, which is why `PatientForm` loads the patient in `ngOnInit` and reads `this.id()` there.

## 2. Standalone components

There are no NgModules. Each component lists what it uses in `imports`. The app boots with `bootstrapApplication(App, appConfig)` in `main.ts`. Benefits: less boilerplate, clearer dependencies, and easy lazy loading. You will still meet NgModules in older codebases (`@NgModule({ declarations, imports, providers })`), so recognise them in interviews.

## 3. TypeScript interfaces and types

`models/*.model.ts` mirror the Java DTOs, so the compiler catches typos in property names:
```ts
export type Role = 'ADMIN' | 'DOCTOR' | 'RECEPTIONIST' | 'PATIENT';   // union type ≈ Java enum
export interface Page<T> { content: T[]; page: number; totalElements: number; … } // generic, like PageResponse<T>
export interface CreateUserRequest { role: Exclude<Role, 'PATIENT'>; … }     // utility type
```
`Record<Gender, string>` (`GENDER_LABELS`) is a typed map that **must** contain every gender. Interfaces do not exist at runtime. If the backend sends something different, TypeScript cannot know, which is why the shapes follow the Java records exactly.

## 4. Data binding

From `features/auth/login/login.html`:

| Syntax | Direction | Example |
|---|---|---|
| `{{ expr }}` | class → view (text) | `{{ errorText() }}` |
| `[property]="expr"` | class → view (property) | `[disabled]="submitting()"` |
| `(event)="handler()"` | view → class | `(click)="hidePassword.set(!hidePassword())"` |
| `[attr.x]` / `[class.x]` / `[style.x.%]` | attribute, class, style | `[attr.aria-label]`, `[class.selected]`, `[style.height.%]` (bar chart) |
| `[formControl]` / `formControlName` | two-way with a form | login form |

## 5. Directives and control flow

**Built-in control flow** (Angular 17+), from `patient-detail.html`:
```html
@if (patient(); as p) { … } @else { … }
@for (bar of bars(); track bar.label) { … }      <!-- track = identity, like equals/hashCode for diffing -->
```
**Attribute directives** change an element: `routerLinkActive="active"` in the shell.

**Custom structural directive:** `shared/directives/has-role.directive.ts`:
```html
<button *appHasRole="['ADMIN']">Delete</button>
```
It creates or destroys its element based on the user's roles and uses `effect()` to react when the roles signal changes. **It only hides UI; the API still checks permissions.**

## 6. Dependency injection

```ts
@Injectable({ providedIn: 'root' })        // one shared instance (singleton)
export class PatientService {
  private readonly http = inject(HttpClient);
}
```
- `inject()` works in field initialisers, constructors, guards and interceptors.
- App-wide providers live in `app.config.ts` (HttpClient + interceptor, router, date locale).
- **Tests swap implementations** exactly like `@MockitoBean`: `{ provide: AuthService, useValue: fakeAuth }` (see `guards.spec.ts`).
- Injection tokens carry non-class values: `MAT_DIALOG_DATA` delivers data to `ConfirmDialog`.

## 7. Services

One service per backend resource (`patient.service.ts`, `doctor.service.ts`, …). Components never build URLs or deal with `HttpParams`:
```ts
search(search: PatientSearch, query: PageQuery = {}): Observable<Page<Patient>> {
  return this.http.get<Page<Patient>>(this.baseUrl, { params: toHttpParams({ ...search, ...query }) });
}
```
`toHttpParams` drops empty values, so `?q=&gender=` is never sent (tested in `patient.service.spec.ts`).

## 8. Routing

`app.routes.ts`:
```ts
{ path: '', component: Shell, canActivate: [authGuard], canActivateChild: [roleGuard], children: [
    { path: 'patients', data: { roles: STAFF }, children: [
        { path: '', loadComponent: () => import('./features/patients/patient-list/patient-list').then(m => m.PatientList) },
        { path: ':id', loadComponent: … PatientDetail },
        { path: ':id/edit', data: { roles: FRONT_DESK }, loadComponent: … PatientForm },
```
- **Lazy loading** (`loadComponent`): each page's code downloads on first visit. The build output lists `patient-list`, `dashboard`… as separate chunks.
- **Nested routes**: `Shell` contains `<router-outlet />`, and child pages render inside the sidebar layout.
- **Route params as inputs**: `withComponentInputBinding()` + `readonly id = input.required({ transform: numberAttribute })` in `PatientDetail`. Query params work the same way (`?patientId=1` → `patientId` input in `AppointmentForm`).
- Navigation: `routerLink="/patients/new"` in templates, `router.navigate(['/patients', id])` in code.
- `title` on each route sets the browser tab title.

## 9. Reactive Forms

`features/patients/patient-form/patient-form.ts`:
```ts
readonly form = inject(FormBuilder).group({
  firstName: ['', [Validators.required, Validators.maxLength(100)]],
  dateOfBirth: [null as Date | null, [Validators.required, pastDate]],
  phone: ['', [Validators.required, phoneNumber]],
});
```
Template: `<form [formGroup]="form">` + `<input formControlName="firstName">` + `@if (form.controls.firstName.hasError('required')) { <mat-error>… }`.

| Concept | Where |
|---|---|
| Built-in validators | `Validators.required`, `.email`, `.pattern` |
| Custom validator (function) | `phoneNumber`, `pastDate` in `medicore.validators.ts` |
| **Cross-field** validator (on the group) | `timeRangeValidator` in `doctor-form.ts` ("from" < "to") |
| `nonNullable` | `login.ts`: `reset()` returns to `''`, not `null` |
| `markAllAsTouched()` | show every error when Save is pressed |
| `patchValue` vs `setValue` | edit mode fills some fields (`patchValue`); tests set all (`setValue`) |
| `getRawValue()` → request DTO | `toRequest()` trims, converts blanks → `null`, `Date` → `"yyyy-MM-dd"` |

Why Reactive rather than template-driven forms? The model is in TypeScript, it is testable without the DOM (`patient-form.spec.ts`) and it is strongly typed. Angular also has experimental **Signal Forms**; Reactive Forms remain the stable, widely used API and what most UK job specs mention.

## 10. Signals

A signal is a value that **notifies its readers when it changes**.
```ts
readonly loading = signal(true);                        // writable
this.loading.set(false);                                // write
@if (loading()) { <mat-progress-bar … /> }              // read (call it like a function)

readonly chartData = computed(() =>                     // derived, cached, recalculated when stats() changes
  (this.stats()?.appointmentsLast7Days ?? []).map(day => ({ label: …, value: day.count })));

effect(() => { /* runs again whenever a signal it read changes */ });   // has-role.directive.ts
```
- `input()` / `input.required()` are signal-based component inputs.
- `this.doctors.update(list => list.map(…))` creates a **new** array. Signals compare by reference, so mutating in place (`push`) would not notify anyone.
- **Zoneless:** MediCore has no zone.js. Angular re-renders a component when a signal its template reads changes, or after a template event. So **component state must live in signals**: setting a plain field inside an HTTP `subscribe` would not update the screen. This is the main habit change for developers coming from older Angular.

## 11. RxJS and Observables

An `Observable` is a **lazy stream** of 0..n values over time. Nothing happens until you `subscribe()`. `HttpClient` returns cold observables that emit once and complete.

| Operator | MediCore example | Meaning |
|---|---|---|
| `debounceTime(300)` | patient search box | wait until typing pauses |
| `distinctUntilChanged()` | search box | ignore repeated values |
| `switchMap` | patient autocomplete, available slots, "confirm then delete" | switch to a new inner request and **cancel the previous one** |
| `combineLatest` | doctor + date → load slots | emit when either input changes |
| `merge` | doctor-list filters | one stream from several sources |
| `filter` | `afterClosed().pipe(filter(confirmed => confirmed === true))` | continue only if confirmed |
| `map`, `tap` | `auth.service.ts` login | transform / side effect (store the session) |
| `catchError` | slots / autocomplete | turn an error into a safe fallback `of([])` |
| `takeUntilDestroyed()` | every `valueChanges` subscription | auto-unsubscribe when the component is destroyed (no memory leaks) |
| `toSignal()` | shell `isHandset`, `patientOptions` | bridge a stream into a signal |

Example from `appointment-form.ts`:
```ts
combineLatest([doctorId$, date$]).pipe(
  switchMap(([doctorId, date]) => !doctorId || !date
      ? of([])
      : this.doctorService.availableSlots(doctorId, toIsoDate(date))),
  takeUntilDestroyed(),
).subscribe(slots => this.slots.set(slots));
```
If the user picks a new date before the old response arrives, `switchMap` cancels the old HTTP call, so stale slots can never overwrite fresh ones.

## 12. Signals vs RxJS – when to use which

| Use **signals** for… | Use **RxJS** for… |
|---|---|
| State that has a current value: `currentUser`, `patients`, `loading`, `pageIndex` | Events over time: keystrokes, `valueChanges`, dialog results, screen-size changes |
| Derived values: `computed(() => …)` (chart data, filtered nav items) | Async work that may need cancelling, retrying or combining (`switchMap`, `combineLatest`) |
| Template binding (cheap, precise updates) | HTTP (HttpClient returns Observables) |

Bridge between them: `toSignal(observable$)` and `toObservable(signal)`. In MediCore: **HTTP and input streams are RxJS; what the template shows is a signal.** `AuthService` is the cleanest example: login is an Observable, and the session is a signal.

## 13. HttpClient and talking to Spring Boot

```mermaid
sequenceDiagram
    participant C as PatientList (component)
    participant S as PatientService
    participant I as authInterceptor
    participant P as ng serve proxy / nginx
    participant B as Spring Boot
    C->>S: search({q:'ben'}, {page:0,size:10})
    S->>I: GET /api/patients?q=ben&page=0&size=10
    I->>P: + Authorization: Bearer eyJ…
    P->>B: http://localhost:8080/api/patients?…
    B-->>C: 200 Page<PatientResponse> (JSON → typed Page<Patient>)
    C->>C: patients.set(page.content) → table re-renders
```
- The JSON keys equal the Java record component names, so the TypeScript interfaces match one-to-one.
- `API_BASE_URL = '/api'` is relative. In development `proxy.conf.json` forwards to `:8080`; in Docker nginx does. The browser sees one origin, so CORS is not an issue.
- Errors arrive as `HttpErrorResponse`. `error.error` is the backend's `ApiError` JSON, which `errorMessage()` turns into a friendly string.

## 14. Route guards

`guards/auth.guard.ts` (functional guard):
```ts
export const authGuard: CanActivateFn = (_route, state) =>
  inject(AuthService).isLoggedIn() ? true
    : inject(Router).createUrlTree(['/login'], { queryParams: { returnUrl: state.url } });
```
Return `true` to continue, or a `UrlTree` to redirect. `roleGuard` reads `route.data['roles']`. `guestGuard` keeps logged-in users away from `/login`. **Guards are UX, not security**: Spring Security protects the data.

## 15. HTTP interceptors

`interceptors/auth.interceptor.ts` is a function that sees **every** request:
1. clones the request and adds `Authorization: Bearer …` (requests are immutable), **only** for `/api` URLs;
2. on a 401 (expired token) logs out and redirects to `/login?reason=session-expired`, then re-throws so the component can react too.

It is registered once with `provideHttpClient(withInterceptors([authInterceptor]))`.

## 16. Component communication

| Pattern | MediCore example |
|---|---|
| Parent → child: `input()` | `<app-status-chip [status]="a.status" />` |
| Child → parent: `output()` / events | `(page)="onPage($event)"` on `mat-paginator` (same mechanism you would use for your own `output()`) |
| Content projection: `<ng-content />` | `PageHeader` renders the action buttons the parent passes in |
| Shared service with signals | `AuthService.currentUser` read by the shell, dashboard and guards |
| Dialog data in/out | `MAT_DIALOG_DATA` in, `dialogRef.close(result)` out → `afterClosed()` |
| Router | query params `?patientId=1` from patient detail → booking form |

## 17. Error handling

- **Per request:** `subscribe({ next, error })`, with the error shown via `NotificationService.error()` (snackbar) or an inline alert (login).
- **Centrally:** the interceptor handles 401. `errorMessage()` formats `ApiError` (field errors, status 0 = server down).
- **Global:** `provideBrowserGlobalErrorListeners()` reports uncaught errors.
- **Defensive UI:** loading bars, empty states, retry button on the dashboard, and the slot list refreshed after a 409.

## 18. Unit testing (Vitest + TestBed)

| Technique | File |
|---|---|
| Pure function tests | `date.utils.spec.ts`, `medicore.validators.spec.ts` |
| `HttpTestingController`: assert the request, flush a fake response | `auth.service.spec.ts`, `patient.service.spec.ts` |
| Interceptor registered like production | `auth.interceptor.spec.ts` |
| Functional guards in `TestBed.runInInjectionContext` | `guards.spec.ts` |
| Component with real template + fake service (`vi.fn()`) | `login.spec.ts`, `dashboard.spec.ts` |
| Setting signal inputs: `fixture.componentRef.setInput('status', 'CANCELLED')` | `shared-components.spec.ts` |
| Zoneless: `await fixture.whenStable()` after changes | all component specs |

`npm run test:ci` runs them once (62 tests).

## 19. Performance techniques used

- `ChangeDetectionStrategy.OnPush` + signals + zoneless → minimal re-rendering.
- Lazy-loaded routes → initial download ≈ 164 kB compressed (production build).
- `@for (…; track item.id)` → DOM nodes are reused, not recreated.
- `computed()` caches derived values. Pure pipes (`shortTime`) only recompute when inputs change.
- Server-side pagination and filtering; `debounceTime` stops a request on every keystroke; `switchMap` cancels outdated requests.
- Fonts are self-hosted, and the bar chart uses no chart library.

## 20. Exercises to practise

1. Add a "Specialisation" column filter to the appointments list (service param → filter control → `reload`).
2. Turn the patient search into `toSignal(valueChanges.pipe(debounceTime…))` and remove the manual subscription.
3. Write a component test for `ConfirmDialog` (provide `MAT_DIALOG_DATA`).
4. Add an `output()` called `slotSelected` by extracting the slot grid into its own component.
5. Add a `canDeactivate` guard that warns about unsaved changes on `PatientForm` (`form.dirty`).
