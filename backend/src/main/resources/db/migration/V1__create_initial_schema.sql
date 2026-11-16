-- =====================================================================
-- MediCore – V1: initial schema
-- PostgreSQL 16+. All timestamps are TIMESTAMPTZ (stored in UTC).
-- =====================================================================

-- btree_gist lets us combine "=" on doctor_id with "&&" (overlaps) on a time range
-- in one EXCLUDE constraint. It is a trusted extension, so the database owner can create it.
CREATE EXTENSION IF NOT EXISTS btree_gist;

-- ---------------------------------------------------------------------
-- roles
-- ---------------------------------------------------------------------
CREATE TABLE roles (
    id          BIGSERIAL    PRIMARY KEY,
    name        VARCHAR(30)  NOT NULL,
    description VARCHAR(255),
    CONSTRAINT uk_roles_name UNIQUE (name),
    CONSTRAINT ck_roles_name CHECK (name IN ('ADMIN', 'DOCTOR', 'RECEPTIONIST', 'PATIENT'))
);

-- ---------------------------------------------------------------------
-- users (login accounts)
-- ---------------------------------------------------------------------
CREATE TABLE users (
    id            BIGSERIAL    PRIMARY KEY,
    email         VARCHAR(255) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,           -- BCrypt hash, never plain text
    full_name     VARCHAR(150) NOT NULL,
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    last_login_at TIMESTAMPTZ,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);
-- Case-insensitive uniqueness: "Admin@x.com" and "admin@x.com" are the same account
CREATE UNIQUE INDEX uk_users_email_lower ON users (LOWER(email));

-- ---------------------------------------------------------------------
-- user_roles (many-to-many join table)
-- ---------------------------------------------------------------------
CREATE TABLE user_roles (
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    CONSTRAINT pk_user_roles PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id) REFERENCES roles (id) ON DELETE RESTRICT
);
CREATE INDEX idx_user_roles_role ON user_roles (role_id);

-- ---------------------------------------------------------------------
-- patients
-- ---------------------------------------------------------------------
CREATE TABLE patients (
    id                      BIGSERIAL    PRIMARY KEY,
    user_id                 BIGINT,
    first_name              VARCHAR(100) NOT NULL,
    last_name               VARCHAR(100) NOT NULL,
    date_of_birth           DATE         NOT NULL,
    gender                  VARCHAR(20)  NOT NULL,
    email                   VARCHAR(255),
    phone                   VARCHAR(30)  NOT NULL,
    address_line            VARCHAR(255),
    city                    VARCHAR(100),
    postcode                VARCHAR(20),
    emergency_contact_name  VARCHAR(150),
    emergency_contact_phone VARCHAR(30),
    created_at              TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at              TIMESTAMPTZ  NOT NULL DEFAULT now(),
    deleted_at              TIMESTAMPTZ,                  -- soft delete marker
    CONSTRAINT uk_patients_user UNIQUE (user_id),          -- one-to-one with users
    CONSTRAINT fk_patients_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT ck_patients_gender CHECK (gender IN ('FEMALE', 'MALE', 'OTHER', 'PREFER_NOT_TO_SAY')),
    CONSTRAINT ck_patients_dob CHECK (date_of_birth >= DATE '1900-01-01')
);
-- Email must be unique among *active* patients only (soft-deleted rows are ignored)
CREATE UNIQUE INDEX uk_patients_email_active
    ON patients (LOWER(email)) WHERE deleted_at IS NULL AND email IS NOT NULL;
CREATE INDEX idx_patients_name ON patients (LOWER(last_name), LOWER(first_name));
CREATE INDEX idx_patients_active ON patients (id) WHERE deleted_at IS NULL;

-- ---------------------------------------------------------------------
-- doctors
-- ---------------------------------------------------------------------
CREATE TABLE doctors (
    id                   BIGSERIAL    PRIMARY KEY,
    user_id              BIGINT,
    first_name           VARCHAR(100) NOT NULL,
    last_name            VARCHAR(100) NOT NULL,
    email                VARCHAR(255) NOT NULL,
    phone                VARCHAR(30),
    specialisation       VARCHAR(100) NOT NULL,
    gmc_number           VARCHAR(7)   NOT NULL,
    available_from       TIME         NOT NULL,
    available_to         TIME         NOT NULL,
    consultation_minutes INTEGER      NOT NULL DEFAULT 30,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    deleted_at           TIMESTAMPTZ,
    CONSTRAINT uk_doctors_user UNIQUE (user_id),
    CONSTRAINT uk_doctors_gmc UNIQUE (gmc_number),
    CONSTRAINT fk_doctors_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT ck_doctors_gmc_format CHECK (gmc_number ~ '^[0-9]{7}$'),
    CONSTRAINT ck_doctors_hours CHECK (available_from < available_to),
    CONSTRAINT ck_doctors_consultation CHECK (consultation_minutes BETWEEN 10 AND 120)
);
CREATE UNIQUE INDEX uk_doctors_email_active ON doctors (LOWER(email)) WHERE deleted_at IS NULL;
CREATE INDEX idx_doctors_specialisation ON doctors (specialisation);

-- One row per working day (normalised instead of a comma-separated string)
CREATE TABLE doctor_working_days (
    doctor_id   BIGINT      NOT NULL,
    day_of_week VARCHAR(10) NOT NULL,
    CONSTRAINT pk_doctor_working_days PRIMARY KEY (doctor_id, day_of_week),
    CONSTRAINT fk_working_days_doctor FOREIGN KEY (doctor_id) REFERENCES doctors (id) ON DELETE CASCADE,
    CONSTRAINT ck_working_days_day CHECK (day_of_week IN
        ('MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'))
);

-- ---------------------------------------------------------------------
-- appointments
-- ---------------------------------------------------------------------
CREATE TABLE appointments (
    id                  BIGSERIAL     PRIMARY KEY,
    patient_id          BIGINT        NOT NULL,
    doctor_id           BIGINT        NOT NULL,
    appointment_date    DATE          NOT NULL,
    start_time          TIME          NOT NULL,
    end_time            TIME          NOT NULL,
    status              VARCHAR(20)   NOT NULL DEFAULT 'SCHEDULED',
    reason              VARCHAR(500)  NOT NULL,
    notes               VARCHAR(2000),
    cancellation_reason VARCHAR(500),
    created_by          BIGINT,
    version             BIGINT        NOT NULL DEFAULT 0,  -- optimistic locking
    created_at          TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT fk_appointments_patient FOREIGN KEY (patient_id) REFERENCES patients (id) ON DELETE RESTRICT,
    CONSTRAINT fk_appointments_doctor FOREIGN KEY (doctor_id) REFERENCES doctors (id) ON DELETE RESTRICT,
    CONSTRAINT fk_appointments_created_by FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT ck_appointments_status CHECK (status IN ('SCHEDULED', 'COMPLETED', 'CANCELLED')),
    CONSTRAINT ck_appointments_times CHECK (start_time < end_time),
    -- The database itself refuses two overlapping, non-cancelled appointments for one doctor.
    -- This is what makes double-booking impossible even under concurrent requests.
    CONSTRAINT ex_appointments_no_doctor_overlap EXCLUDE USING gist (
        doctor_id WITH =,
        tsrange(appointment_date + start_time, appointment_date + end_time) WITH &&
    ) WHERE (status <> 'CANCELLED')
);
CREATE INDEX idx_appointments_doctor_date ON appointments (doctor_id, appointment_date);
CREATE INDEX idx_appointments_patient_date ON appointments (patient_id, appointment_date);
CREATE INDEX idx_appointments_date_status ON appointments (appointment_date, status);

-- ---------------------------------------------------------------------
-- audit_logs (append-only, no FKs on purpose)
-- ---------------------------------------------------------------------
CREATE TABLE audit_logs (
    id          BIGSERIAL     PRIMARY KEY,
    actor_email VARCHAR(255)  NOT NULL,
    action      VARCHAR(50)   NOT NULL,
    entity_type VARCHAR(50)   NOT NULL,
    entity_id   BIGINT,
    details     VARCHAR(1000),
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE INDEX idx_audit_logs_created_at ON audit_logs (created_at DESC);
CREATE INDEX idx_audit_logs_entity ON audit_logs (entity_type, entity_id);
