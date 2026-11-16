import { Appointment } from '../models/appointment.model';
import { CurrentUser, LoginResponse, Role } from '../models/auth.model';
import { DashboardStatistics } from '../models/dashboard.model';
import { Patient } from '../models/patient.model';

/** Synthetic objects shared by the frontend tests. */
export function user(roles: Role[] = ['ADMIN'], overrides: Partial<CurrentUser> = {}): CurrentUser {
  return {
    id: 1,
    email: 'admin@medicore.example',
    fullName: 'Alex Morgan',
    roles,
    patientId: null,
    doctorId: null,
    ...overrides,
  };
}

export function loginResponse(roles: Role[] = ['ADMIN'], minutesValid = 60): LoginResponse {
  return {
    accessToken: 'header.payload.signature',
    tokenType: 'Bearer',
    expiresAt: new Date(Date.now() + minutesValid * 60_000).toISOString(),
    user: user(roles),
  };
}

export function patient(overrides: Partial<Patient> = {}): Patient {
  return {
    id: 1,
    patientNumber: 'MCP-000001',
    firstName: 'Olivia',
    lastName: 'Bennett',
    fullName: 'Olivia Bennett',
    dateOfBirth: '1990-04-12',
    age: 36,
    gender: 'FEMALE',
    email: 'olivia.bennett@example.com',
    phone: '07700 900001',
    addressLine: '12 Example Road',
    city: 'London',
    postcode: 'E1 6AN',
    emergencyContactName: 'Mark Bennett',
    emergencyContactPhone: '07700 900101',
    hasLoginAccount: true,
    createdAt: '2026-11-01T09:00:00Z',
    updatedAt: '2026-11-01T09:00:00Z',
    ...overrides,
  };
}

export function appointment(overrides: Partial<Appointment> = {}): Appointment {
  return {
    id: 10,
    patientId: 1,
    patientName: 'Olivia Bennett',
    doctorId: 1,
    doctorName: 'Dr Anika Patel',
    doctorSpecialisation: 'General Practice',
    appointmentDate: '2026-11-20',
    startTime: '09:30:00',
    endTime: '10:00:00',
    status: 'SCHEDULED',
    reason: 'Annual health check',
    notes: null,
    cancellationReason: null,
    createdAt: '2026-11-12T09:00:00Z',
    updatedAt: '2026-11-12T09:00:00Z',
    ...overrides,
  };
}

export function dashboardStats(): DashboardStatistics {
  return {
    totalPatients: 12,
    totalDoctors: 5,
    totalAppointments: 17,
    todaysAppointments: 4,
    scheduledAppointments: 9,
    completedAppointments: 6,
    cancelledAppointments: 2,
    appointmentsLast7Days: [
      { date: '2026-11-06', count: 1 },
      { date: '2026-11-07', count: 0 },
      { date: '2026-11-08', count: 2 },
      { date: '2026-11-09', count: 1 },
      { date: '2026-11-10', count: 3 },
      { date: '2026-11-11', count: 2 },
      { date: '2026-11-12', count: 4 },
    ],
    recentAppointments: [appointment()],
  };
}
