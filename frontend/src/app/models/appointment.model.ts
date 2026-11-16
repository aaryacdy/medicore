export type AppointmentStatus = 'SCHEDULED' | 'COMPLETED' | 'CANCELLED';

export const APPOINTMENT_STATUSES: AppointmentStatus[] = ['SCHEDULED', 'COMPLETED', 'CANCELLED'];

/** Mirrors AppointmentResponse.java */
export interface Appointment {
  id: number;
  patientId: number;
  patientName: string;
  doctorId: number;
  doctorName: string;
  doctorSpecialisation: string;
  appointmentDate: string;
  startTime: string;
  endTime: string;
  status: AppointmentStatus;
  reason: string;
  notes: string | null;
  cancellationReason: string | null;
  createdAt: string;
  updatedAt: string;
}

/** The end time is NOT sent: the server calculates it from the doctor's consultation length. */
export interface AppointmentRequest {
  patientId: number;
  doctorId: number;
  appointmentDate: string;
  startTime: string;
  reason: string;
  notes: string | null;
}

export interface StatusUpdateRequest {
  status: AppointmentStatus;
  cancellationReason?: string | null;
}

export interface AppointmentSearch {
  from?: string;
  to?: string;
  status?: AppointmentStatus | '';
  doctorId?: number | null;
  patientId?: number | null;
}
