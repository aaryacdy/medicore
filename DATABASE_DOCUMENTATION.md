# MediCore – Database Documentation

PostgreSQL 17 (Docker image; schema also verified on PostgreSQL 16). The schema is owned by **Flyway**: Hibernate only *validates* it (`ddl-auto: validate`).

## 1. Migrations

| File | Location | Runs in | Contents |
|---|---|---|---|
| `V1__create_initial_schema.sql` | `db/migration` | every profile | Extension, tables, constraints, indexes |
| `V2__insert_initial_roles.sql` | `db/migration` | every profile | The four roles (reference data) |
| `V3__insert_demo_data.sql` | `db/demo` | `dev`, `demo` only | Synthetic users, doctors, patients, appointments |

Rules followed:
- **Never edit a migration that has been applied.** Add `V4__…` instead, because Flyway checksums detect edits.
- Demo data lives in a separate location, so production (`prod` profile) never receives demo accounts.
- `V3` dates are relative to `CURRENT_DATE`, so a fresh database always has "today's" appointments.

## 2. ER diagram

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
        varchar email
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
        bigint created_by FK
        bigint version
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

## 3. Relationships

| Relationship | Type | Implemented by |
|---|---|---|
| users ↔ roles | many-to-many | `user_roles` join table, composite PK |
| users ↔ patients | optional one-to-one | `patients.user_id` UNIQUE, nullable, `ON DELETE SET NULL` |
| users ↔ doctors | optional one-to-one | `doctors.user_id` UNIQUE, nullable |
| doctors → working days | one-to-many | `doctor_working_days` (JPA `@ElementCollection`) |
| patients → appointments | one-to-many | `appointments.patient_id` FK `ON DELETE RESTRICT` |
| doctors → appointments | one-to-many | `appointments.doctor_id` FK `ON DELETE RESTRICT` |
| users → appointments (creator) | one-to-many, optional | `appointments.created_by` FK `ON DELETE SET NULL` |

`RESTRICT` on appointments means a patient or doctor row can never be hard-deleted while appointments exist. Combined with soft delete, appointment history is never lost.

## 4. Tables

### users
| Column | Type | Constraints |
|---|---|---|
| id | BIGSERIAL | PK |
| email | VARCHAR(255) | NOT NULL; unique index on `LOWER(email)` |
| password_hash | VARCHAR(100) | NOT NULL; BCrypt (60 chars) |
| full_name | VARCHAR(150) | NOT NULL |
| active | BOOLEAN | NOT NULL DEFAULT TRUE |
| last_login_at | TIMESTAMPTZ | |
| created_at / updated_at | TIMESTAMPTZ | NOT NULL DEFAULT now() |

### roles / user_roles
`roles.name` is UNIQUE and CHECKed to `ADMIN | DOCTOR | RECEPTIONIST | PATIENT`. `user_roles(user_id, role_id)` is the PK; there is an extra index on `role_id` for "who has role X" queries.

### patients
| Column | Type | Constraints / notes |
|---|---|---|
| id | BIGSERIAL | PK. Shown in the UI as `MCP-000042`. |
| user_id | BIGINT | FK users, UNIQUE, nullable |
| first_name, last_name | VARCHAR(100) | NOT NULL |
| date_of_birth | DATE | NOT NULL, CHECK ≥ 1900-01-01 (future dates rejected by Bean Validation `@Past`) |
| gender | VARCHAR(20) | CHECK in (FEMALE, MALE, OTHER, PREFER_NOT_TO_SAY) |
| email | VARCHAR(255) | optional; **partial unique index** `LOWER(email) WHERE deleted_at IS NULL AND email IS NOT NULL` |
| phone | VARCHAR(30) | NOT NULL |
| address_line, city, postcode | VARCHAR | optional |
| emergency_contact_name/phone | VARCHAR | optional |
| deleted_at | TIMESTAMPTZ | soft-delete marker |

### doctors
| Column | Type | Constraints / notes |
|---|---|---|
| gmc_number | VARCHAR(7) | UNIQUE, CHECK `~ '^[0-9]{7}$'` (UK GMC format; synthetic values) |
| email | VARCHAR(255) | partial unique index among non-deleted doctors |
| available_from / available_to | TIME | CHECK from < to |
| consultation_minutes | INTEGER | CHECK 10–120, default 30 |
| specialisation | VARCHAR(100) | indexed for filtering |

### appointments
| Column | Type | Constraints / notes |
|---|---|---|
| appointment_date | DATE | NOT NULL |
| start_time / end_time | TIME | CHECK start < end; end is calculated by the server |
| status | VARCHAR(20) | CHECK in (SCHEDULED, COMPLETED, CANCELLED), default SCHEDULED |
| reason | VARCHAR(500) | NOT NULL |
| notes, cancellation_reason | VARCHAR | optional |
| version | BIGINT | optimistic locking (`@Version`) |
| **ex_appointments_no_doctor_overlap** | EXCLUDE | `USING gist (doctor_id WITH =, tsrange(date+start, date+end) WITH &&) WHERE status <> 'CANCELLED'` |

### audit_logs
Append-only. **No foreign keys on purpose**, so history survives user or record removal. Indexed by `created_at DESC` and `(entity_type, entity_id)`.

## 5. Indexes and why they exist

| Index | Serves |
|---|---|
| `uk_users_email_lower` | Login lookup (`findByEmailIgnoreCase`) + uniqueness |
| `uk_patients_email_active` | Duplicate-email check; ignores soft-deleted rows |
| `idx_patients_name` | Sorting/searching by surname |
| `idx_doctors_specialisation` | Directory filter |
| `idx_appointments_doctor_date` | Overlap check, free-slot calculation, doctor's calendar |
| `idx_appointments_patient_date` | Patient history, patient overlap check |
| `idx_appointments_date_status` | Dashboard ("today", per-status counts), list filters |
| GiST index behind the EXCLUDE constraint | Overlap detection on time ranges |

Text search uses `LIKE '%term%'`, which a B-tree index cannot use. That is fine for a clinic-sized table. For large volumes, add a `pg_trgm` GIN index (see future improvements).

## 6. Soft delete

Patients and doctors get `deleted_at` instead of `DELETE`:
- appointment history and audit references stay valid;
- partial unique indexes let a new record reuse the email of a deleted one;
- every repository method used by the API filters `deleted_at IS NULL`.

## 7. Verified behaviour

The migrations were applied to a real PostgreSQL 16 server with `psql`, and these checks were run:

| Check | Result |
|---|---|
| V1, V2, V3 apply cleanly | ✅ 5 users, 12 patients, 5 doctors, 17 appointments, 29 working-day rows |
| Overlapping booking for the same doctor (16:15–16:45 vs 16:30–17:00) | ✅ rejected by `ex_appointments_no_doctor_overlap` |
| Re-using a slot freed by a CANCELLED appointment | ✅ allowed |
| Adjacent slot (15:30–16:00 next to 16:00–16:30) | ✅ allowed (`[)` range semantics) |
| Duplicate active patient email (different case) | ✅ rejected by `uk_patients_email_active` |
| GMC number `12AB` | ✅ rejected by `ck_doctors_gmc_format` |
| Status `DONE` | ✅ rejected by `ck_appointments_status` |

`DatabaseIT` repeats the important checks automatically with Testcontainers.

## 8. Useful queries

```sql
-- Today's schedule per doctor
SELECT d.last_name, a.start_time, a.end_time, p.first_name || ' ' || p.last_name AS patient, a.status
FROM appointments a
JOIN doctors d ON d.id = a.doctor_id
JOIN patients p ON p.id = a.patient_id
WHERE a.appointment_date = CURRENT_DATE
ORDER BY d.last_name, a.start_time;

-- Appointments per status (dashboard)
SELECT status, COUNT(*) FROM appointments GROUP BY status;

-- Busiest doctors over the last 30 days
SELECT d.first_name, d.last_name, COUNT(*) AS completed
FROM appointments a JOIN doctors d ON d.id = a.doctor_id
WHERE a.status = 'COMPLETED' AND a.appointment_date >= CURRENT_DATE - 30
GROUP BY d.id ORDER BY completed DESC;

-- Explain the overlap check (should use the doctor/date index)
EXPLAIN ANALYZE
SELECT 1 FROM appointments
WHERE doctor_id = 1 AND appointment_date = CURRENT_DATE + 1 AND status <> 'CANCELLED'
  AND start_time < '10:30' AND end_time > '10:00';
```

## 9. Connecting

```bash
docker compose exec postgres psql -U medicore -d medicore
\dt                           -- list tables
\d+ appointments              -- columns, constraints, indexes
SELECT * FROM flyway_schema_history;
```
