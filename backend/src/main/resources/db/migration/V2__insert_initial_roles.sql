-- MediCore – V2: the four application roles (reference data, needed in every environment)
INSERT INTO roles (name, description) VALUES
    ('ADMIN',        'Full access, including user management and deletions'),
    ('DOCTOR',       'Views patients, manages own appointments and availability'),
    ('RECEPTIONIST', 'Registers patients and books appointments'),
    ('PATIENT',      'Views own profile and own appointments');
