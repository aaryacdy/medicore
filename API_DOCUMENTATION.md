# MediCore – API Documentation

- Base URL: `http://localhost:8080/api` (or `/api` through the frontend's proxy)
- Interactive docs: **Swagger UI** at `http://localhost:8080/swagger-ui.html`; raw OpenAPI JSON at `/v3/api-docs`
- Postman: import [`docs/MediCore.postman_collection.json`](docs/MediCore.postman_collection.json). Its *Login* request stores the token automatically.
- Content type: `application/json`. Dates are `yyyy-MM-dd`, times `HH:mm` (sent) / `HH:mm:ss` (returned), instants ISO-8601 UTC.

## Authentication

Every endpoint except login and register needs:

```
Authorization: Bearer <accessToken>
```

### POST /api/auth/login — public
```json
{ "email": "reception@medicore.example", "password": "MediCore@2026" }
```
**200**
```json
{
  "accessToken": "eyJhbGciOiJIUzI1NiJ9…",
  "tokenType": "Bearer",
  "expiresAt": "2026-11-12T11:00:00Z",
  "user": { "id": 2, "email": "reception@medicore.example", "fullName": "Riya Shah",
            "roles": ["RECEPTIONIST"], "patientId": null, "doctorId": null }
}
```
**401** wrong credentials (same message for unknown email): `"Invalid email or password"`. **401** deactivated account. **400** validation.

### POST /api/auth/register — public (creates a PATIENT)
```json
{ "firstName": "Hannah", "lastName": "Wright", "email": "hannah.w@example.com", "password": "Secure123",
  "dateOfBirth": "2001-05-02", "gender": "FEMALE", "phone": "07700 900009" }
```
**201** same body as login. **409** email already has an account or a patient record. Password rule: 8–72 characters, at least one letter and one number.

### GET /api/auth/me
**200** `CurrentUserResponse` (as `user` above).

---

## Pagination, sorting, filtering

List endpoints accept `page` (0-based, default 0), `size` (default 10, max 100) and `sort=field,asc|desc`. Unknown sort fields fall back to the default. The response shape:

```json
{ "content": [ … ], "page": 0, "size": 10, "totalElements": 12, "totalPages": 2, "first": true, "last": false }
```

---

## Patients

| Method | Path | Roles | Notes |
|---|---|---|---|
| GET | `/api/patients?q=&gender=&page=&size=&sort=` | ADMIN, RECEPTIONIST, DOCTOR | `q` searches name, email, phone; sort fields `lastName`, `firstName`, `dateOfBirth`, `createdAt` |
| GET | `/api/patients/{id}` | ADMIN, RECEPTIONIST, DOCTOR | 404 if unknown or soft-deleted |
| GET | `/api/patients/me` | PATIENT | the caller's own record |
| GET | `/api/patients/{id}/appointments` | ADMIN, RECEPTIONIST, DOCTOR | history, newest first |
| POST | `/api/patients` | ADMIN, RECEPTIONIST | **201** + `Location` header |
| PUT | `/api/patients/{id}` | ADMIN, RECEPTIONIST | full update |
| DELETE | `/api/patients/{id}` | ADMIN | **204**; soft delete; **400** if upcoming scheduled appointments exist |

Request body (`PatientRequest`):
```json
{
  "firstName": "Mohammed", "lastName": "Hussain", "dateOfBirth": "1978-09-30", "gender": "MALE",
  "email": "m.hussain@example.com", "phone": "07700 900002",
  "addressLine": "5 Sample Street", "city": "London", "postcode": "E15 2GW",
  "emergencyContactName": "Aisha Hussain", "emergencyContactPhone": "07700 900102"
}
```
Required: `firstName`, `lastName`, `dateOfBirth` (past), `gender`, `phone`. Response (`PatientResponse`) adds `id`, `patientNumber` ("MCP-000002"), `fullName`, `age`, `hasLoginAccount`, `createdAt`, `updatedAt`.

## Doctors

| Method | Path | Roles | Notes |
|---|---|---|---|
| GET | `/api/doctors?q=&specialisation=&availableOn=MONDAY` | any | directory |
| GET | `/api/doctors/specialisations` | any | `["Cardiology", …]` |
| GET | `/api/doctors/{id}` | any | |
| GET | `/api/doctors/{id}/available-slots?date=2026-11-20` | any | free slots; past slots and non-working days are excluded |
| POST | `/api/doctors` | ADMIN | **201**; 409 on duplicate GMC number or email |
| PUT | `/api/doctors/{id}` | ADMIN | |
| PATCH | `/api/doctors/{id}/availability` | ADMIN, or the doctor for their own profile | 403 for another doctor |
| DELETE | `/api/doctors/{id}` | ADMIN | soft delete; 400 if upcoming appointments |

`DoctorRequest`:
```json
{
  "firstName": "Sophie", "lastName": "Williams", "email": "dr.williams@medicore.example",
  "phone": "020 7946 0103", "specialisation": "Paediatrics", "gmcNumber": "7000003",
  "workingDays": ["MONDAY", "TUESDAY", "WEDNESDAY"], "availableFrom": "09:00", "availableTo": "15:00",
  "consultationMinutes": 20
}
```
`available-slots` response:
```json
[ { "startTime": "09:00:00", "endTime": "09:20:00" }, { "startTime": "09:40:00", "endTime": "10:00:00" } ]
```

## Appointments

| Method | Path | Roles | Notes |
|---|---|---|---|
| GET | `/api/appointments?from=&to=&status=&doctorId=&patientId=` | any | **DOCTOR sees only own; PATIENT sees only own**, whatever the filters |
| GET | `/api/appointments/{id}` | any | 403 if not yours (doctor/patient) |
| POST | `/api/appointments` | ADMIN, RECEPTIONIST | **201**; **409** if the slot is taken |
| PUT | `/api/appointments/{id}` | ADMIN, RECEPTIONIST | reschedule; only SCHEDULED |
| PATCH | `/api/appointments/{id}/status` | see below | |
| DELETE | `/api/appointments/{id}` | ADMIN | only CANCELLED ones |

`AppointmentRequest` (end time is calculated by the server):
```json
{ "patientId": 1, "doctorId": 1, "appointmentDate": "2026-11-20", "startTime": "09:30",
  "reason": "Annual health check", "notes": null }
```
Booking rules (400 if broken): in the future · doctor works that weekday · within the doctor's hours · on a slot boundary (`(start − availableFrom) % consultationMinutes == 0`). Conflict rules (409): doctor overlap · patient overlap · concurrent booking caught by the database.

`StatusUpdateRequest`:
```json
{ "status": "CANCELLED", "cancellationReason": "Patient unwell" }
```
| Transition | Allowed for |
|---|---|
| SCHEDULED → COMPLETED | ADMIN, RECEPTIONIST, own DOCTOR; only after the start time |
| SCHEDULED → CANCELLED | ADMIN, RECEPTIONIST, own DOCTOR, own PATIENT (future appointments only) |
| COMPLETED / CANCELLED → anything | nobody (terminal) |

## Dashboard

`GET /api/dashboard/statistics` (ADMIN, RECEPTIONIST, DOCTOR)
```json
{
  "totalPatients": 12, "totalDoctors": 5, "totalAppointments": 17, "todaysAppointments": 4,
  "scheduledAppointments": 9, "completedAppointments": 6, "cancelledAppointments": 2,
  "appointmentsLast7Days": [ { "date": "2026-11-06", "count": 1 }, … 7 entries ],
  "recentAppointments": [ AppointmentResponse × up to 5 ]
}
```

## Users & audit (ADMIN)

| Method | Path | Notes |
|---|---|---|
| GET | `/api/users` | paginated; never contains password hashes |
| POST | `/api/users` | `{ fullName, email, password, role: ADMIN\|RECEPTIONIST\|DOCTOR, doctorId? }`; DOCTOR needs an unlinked `doctorId`; PATIENT not allowed here (400) |
| PATCH | `/api/users/{id}/status` | `{ "active": false }`; you cannot deactivate yourself |
| GET | `/api/audit-logs?page=&size=` | newest first |

## Errors

All errors use one shape:
```json
{ "timestamp": "2026-11-12T10:15:30Z", "status": 400, "error": "Bad Request", "message": "Validation failed",
  "path": "/api/patients",
  "fieldErrors": [ { "field": "phone", "message": "must be a valid phone number (digits, spaces, +, - or brackets; 7–15 digits)" } ] }
```

| Code | Meaning in MediCore |
|---|---|
| 200 / 201 / 204 | OK / created (with `Location`) / deleted |
| 400 | validation, malformed JSON, wrong parameter type, business rule |
| 401 | not logged in, bad or expired token, wrong credentials |
| 403 | role or ownership not sufficient |
| 404 | not found (or soft-deleted) |
| 405 | wrong HTTP method |
| 409 | duplicate, double booking, concurrent edit |
| 500 | unexpected (details only in server logs) |

## curl walkthrough

```bash
TOKEN=$(curl -s -X POST localhost:8080/api/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"reception@medicore.example","password":"MediCore@2026"}' | jq -r .accessToken)

curl -s "localhost:8080/api/patients?q=bennett" -H "Authorization: Bearer $TOKEN" | jq
curl -s "localhost:8080/api/doctors/1/available-slots?date=$(date -d tomorrow +%F)" -H "Authorization: Bearer $TOKEN" | jq

curl -s -X POST localhost:8080/api/appointments -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d "{\"patientId\":1,\"doctorId\":1,\"appointmentDate\":\"$(date -d tomorrow +%F)\",\"startTime\":\"08:00\",\"reason\":\"Check-up\"}" | jq
# run the same POST again → 409 Conflict
```
