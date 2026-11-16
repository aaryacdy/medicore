-- =====================================================================
-- MediCore – V3: SYNTHETIC demonstration data (dev / demo profiles only)
--
-- This file lives in db/demo, NOT db/migration, so it only runs when the
-- "dev" or "demo" Spring profile adds classpath:db/demo to flyway.locations.
-- It never runs in production.
--
-- Every person below is fictional. Emails use reserved example domains.
-- All demo accounts share the demo password documented in README.md;
-- only its BCrypt hash is stored here. Change it before any real use.
-- =====================================================================

-- ---------- Login accounts ----------
INSERT INTO users (email, password_hash, full_name) VALUES
    ('admin@medicore.example',      '$2a$10$cS3Ztrywi6hOhsgf1QGVVeQcEB/ZEttSKIXzRNnOjhfIEli9p9Bj2', 'Alex Morgan'),
    ('reception@medicore.example',  '$2a$10$cS3Ztrywi6hOhsgf1QGVVeQcEB/ZEttSKIXzRNnOjhfIEli9p9Bj2', 'Riya Shah'),
    ('dr.patel@medicore.example',   '$2a$10$cS3Ztrywi6hOhsgf1QGVVeQcEB/ZEttSKIXzRNnOjhfIEli9p9Bj2', 'Dr Anika Patel'),
    ('dr.okafor@medicore.example',  '$2a$10$cS3Ztrywi6hOhsgf1QGVVeQcEB/ZEttSKIXzRNnOjhfIEli9p9Bj2', 'Dr Daniel Okafor'),
    ('olivia.bennett@example.com',  '$2a$10$cS3Ztrywi6hOhsgf1QGVVeQcEB/ZEttSKIXzRNnOjhfIEli9p9Bj2', 'Olivia Bennett');

INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u JOIN roles r ON
       (u.email = 'admin@medicore.example'     AND r.name = 'ADMIN')
    OR (u.email = 'reception@medicore.example' AND r.name = 'RECEPTIONIST')
    OR (u.email = 'dr.patel@medicore.example'  AND r.name = 'DOCTOR')
    OR (u.email = 'dr.okafor@medicore.example' AND r.name = 'DOCTOR')
    OR (u.email = 'olivia.bennett@example.com' AND r.name = 'PATIENT');

-- ---------- Doctors (GMC numbers are made up) ----------
INSERT INTO doctors (user_id, first_name, last_name, email, phone, specialisation, gmc_number,
                     available_from, available_to, consultation_minutes) VALUES
    ((SELECT id FROM users WHERE email = 'dr.patel@medicore.example'),
        'Anika',  'Patel',    'dr.patel@medicore.example',   '020 7946 0101', 'General Practice', '7000001', '08:00', '17:00', 30),
    ((SELECT id FROM users WHERE email = 'dr.okafor@medicore.example'),
        'Daniel', 'Okafor',   'dr.okafor@medicore.example',  '020 7946 0102', 'Cardiology',       '7000002', '09:00', '16:00', 30),
    (NULL, 'Sophie', 'Williams', 'dr.williams@medicore.example', '020 7946 0103', 'Paediatrics',      '7000003', '09:00', '15:00', 20),
    (NULL, 'James',  'Chen',     'dr.chen@medicore.example',     '020 7946 0104', 'Dermatology',      '7000004', '10:00', '18:00', 30),
    (NULL, 'Fatima', 'Rahman',   'dr.rahman@medicore.example',   '020 7946 0105', 'Orthopaedics',     '7000005', '08:30', '14:30', 45);

-- Dr Patel and Dr Okafor work every day (so "today" always has demo appointments);
-- the others work Monday–Friday.
INSERT INTO doctor_working_days (doctor_id, day_of_week)
SELECT d.id, day FROM doctors d
CROSS JOIN UNNEST(ARRAY['MONDAY','TUESDAY','WEDNESDAY','THURSDAY','FRIDAY','SATURDAY','SUNDAY']) AS day
WHERE d.gmc_number IN ('7000001', '7000002');

INSERT INTO doctor_working_days (doctor_id, day_of_week)
SELECT d.id, day FROM doctors d
CROSS JOIN UNNEST(ARRAY['MONDAY','TUESDAY','WEDNESDAY','THURSDAY','FRIDAY']) AS day
WHERE d.gmc_number IN ('7000003', '7000004', '7000005');

-- ---------- Patients (fictional; 07700 900xxx is an Ofcom drama-reserved range) ----------
INSERT INTO patients (user_id, first_name, last_name, date_of_birth, gender, email, phone,
                      address_line, city, postcode, emergency_contact_name, emergency_contact_phone) VALUES
    ((SELECT id FROM users WHERE email = 'olivia.bennett@example.com'),
           'Olivia',  'Bennett',  '1990-04-12', 'FEMALE', 'olivia.bennett@example.com', '07700 900001', '12 Example Road',  'London',     'E1 6AN',  'Mark Bennett',   '07700 900101'),
    (NULL, 'Mohammed','Hussain',  '1978-09-30', 'MALE',   'm.hussain@example.com',      '07700 900002', '5 Sample Street',  'London',     'E15 2GW', 'Aisha Hussain',  '07700 900102'),
    (NULL, 'Emily',   'Clarke',   '2015-01-22', 'FEMALE', 'clarke.family@example.com',  '07700 900003', '88 Demo Avenue',   'Stratford',  'E15 1XX', 'Laura Clarke',   '07700 900103'),
    (NULL, 'George',  'Thompson', '1952-06-05', 'MALE',   'g.thompson@example.com',     '07700 900004', '3 Test Close',     'Romford',    'RM1 3AA', 'Susan Thompson', '07700 900104'),
    (NULL, 'Priya',   'Nair',     '1985-11-18', 'FEMALE', 'priya.nair@example.com',     '07700 900005', '41 Mock Lane',     'Ilford',     'IG1 1AA', 'Ravi Nair',      '07700 900105'),
    (NULL, 'Liam',    'O''Connor','1999-03-08', 'MALE',   'liam.oconnor@example.com',   '07700 900006', '7 Placeholder St', 'London',     'E2 7DG',  'Niamh O''Connor','07700 900106'),
    (NULL, 'Chloe',   'Evans',    '1993-07-27', 'FEMALE', 'chloe.evans@example.com',    '07700 900007', '19 Fictional Way', 'Barking',    'IG11 8AA','Tom Evans',      '07700 900107'),
    (NULL, 'Kwame',   'Mensah',   '1969-12-14', 'MALE',   'k.mensah@example.com',       '07700 900008', '60 Synthetic Rd',  'London',     'E3 4AA',  'Ama Mensah',     '07700 900108'),
    (NULL, 'Hannah',  'Wright',   '2001-05-02', 'FEMALE', 'hannah.wright@example.com',  '07700 900009', '2 Sandbox Mews',   'Leyton',     'E10 5AA', 'Paul Wright',    '07700 900109'),
    (NULL, 'Alex',    'Kowalski', '1988-08-19', 'OTHER',  'a.kowalski@example.com',     '07700 900010', '14 Trial Gardens', 'Walthamstow','E17 4AA', 'Marta Kowalski', '07700 900110'),
    (NULL, 'Grace',   'Adeyemi',  '1975-02-11', 'FEMALE', 'grace.adeyemi@example.com',  '07700 900011', '9 Specimen Row',   'London',     'E14 9AA', 'Tunde Adeyemi',  '07700 900111'),
    (NULL, 'Samuel',  'Brooks',   '2010-10-03', 'MALE',   NULL,                         '07700 900012', '27 Prototype Ct',  'Hackney',    'E8 1AA',  'Rachel Brooks',  '07700 900112');

-- ---------- Appointments (dates are relative to the day the migration runs) ----------
-- Helper CTE maps short keys to ids so the rows below stay readable.
WITH p AS (SELECT id, phone FROM patients),
     d AS (SELECT id, gmc_number FROM doctors),
     a (patient_phone, doctor_gmc, day_offset, start_t, end_t, status, reason, cancel_reason) AS (VALUES
        -- Past: completed and cancelled
        ('07700 900001', '7000001', -14, TIME '09:00', TIME '09:30', 'COMPLETED', 'Annual health check',              NULL),
        ('07700 900002', '7000002', -10, TIME '10:00', TIME '10:30', 'COMPLETED', 'Follow-up: blood pressure review', NULL),
        ('07700 900004', '7000002',  -7, TIME '11:00', TIME '11:30', 'COMPLETED', 'Chest pain assessment',            NULL),
        ('07700 900005', '7000001',  -5, TIME '14:00', TIME '14:30', 'CANCELLED', 'Medication review',                'Patient requested reschedule'),
        ('07700 900008', '7000001',  -3, TIME '09:30', TIME '10:00', 'COMPLETED', 'Persistent cough',                 NULL),
        ('07700 900006', '7000002',  -2, TIME '13:00', TIME '13:30', 'COMPLETED', 'ECG results discussion',           NULL),
        ('07700 900011', '7000001',  -1, TIME '15:00', TIME '15:30', 'CANCELLED', 'Travel vaccination advice',        'Clinic closed early'),
        ('07700 900009', '7000001',  -1, TIME '10:00', TIME '10:30', 'COMPLETED', 'Sore throat',                      NULL),
        -- Today
        ('07700 900001', '7000001',   0, TIME '16:00', TIME '16:30', 'SCHEDULED', 'Review of test results',           NULL),
        ('07700 900007', '7000001',   0, TIME '16:30', TIME '17:00', 'SCHEDULED', 'Back pain',                        NULL),
        ('07700 900010', '7000002',   0, TIME '15:00', TIME '15:30', 'SCHEDULED', 'Palpitations',                     NULL),
        ('07700 900002', '7000002',   0, TIME '15:30', TIME '16:00', 'SCHEDULED', 'Cholesterol follow-up',            NULL),
        -- Future
        ('07700 900003', '7000001',   2, TIME '09:00', TIME '09:30', 'SCHEDULED', 'Childhood immunisation check',     NULL),
        ('07700 900012', '7000001',   3, TIME '11:00', TIME '11:30', 'SCHEDULED', 'Asthma review',                    NULL),
        ('07700 900004', '7000002',   5, TIME '10:00', TIME '10:30', 'SCHEDULED', 'Cardiology follow-up',             NULL),
        ('07700 900005', '7000001',   7, TIME '14:00', TIME '14:30', 'SCHEDULED', 'Medication review (rebooked)',     NULL),
        ('07700 900011', '7000002',  10, TIME '09:00', TIME '09:30', 'SCHEDULED', 'Exercise tolerance discussion',    NULL)
     )
INSERT INTO appointments (patient_id, doctor_id, appointment_date, start_time, end_time,
                          status, reason, cancellation_reason, created_by)
SELECT p.id, d.id, CURRENT_DATE + a.day_offset, a.start_t, a.end_t, a.status, a.reason, a.cancel_reason,
       (SELECT id FROM users WHERE email = 'reception@medicore.example')
FROM a
JOIN p ON p.phone = a.patient_phone
JOIN d ON d.gmc_number = a.doctor_gmc;

INSERT INTO audit_logs (actor_email, action, entity_type, entity_id, details)
VALUES ('system', 'SEED', 'DATABASE', NULL, 'Synthetic demo data loaded by Flyway V3');
