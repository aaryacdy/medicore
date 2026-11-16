export type DayOfWeek = 'MONDAY' | 'TUESDAY' | 'WEDNESDAY' | 'THURSDAY' | 'FRIDAY' | 'SATURDAY' | 'SUNDAY';

export const DAYS_OF_WEEK: DayOfWeek[] = [
  'MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY',
];

/** Mirrors DoctorResponse.java. Times arrive as "HH:mm:ss" strings. */
export interface Doctor {
  id: number;
  firstName: string;
  lastName: string;
  fullName: string;
  email: string;
  phone: string | null;
  specialisation: string;
  gmcNumber: string;
  workingDays: DayOfWeek[];
  availableFrom: string;
  availableTo: string;
  consultationMinutes: number;
  hasLoginAccount: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface DoctorRequest {
  firstName: string;
  lastName: string;
  email: string;
  phone: string | null;
  specialisation: string;
  gmcNumber: string;
  workingDays: DayOfWeek[];
  availableFrom: string; // "HH:mm"
  availableTo: string;
  consultationMinutes: number;
}

export interface AvailabilityRequest {
  workingDays: DayOfWeek[];
  availableFrom: string;
  availableTo: string;
  consultationMinutes: number;
}

export interface TimeSlot {
  startTime: string;
  endTime: string;
}

export interface DoctorSearch {
  q?: string;
  specialisation?: string;
  availableOn?: DayOfWeek | '';
}
