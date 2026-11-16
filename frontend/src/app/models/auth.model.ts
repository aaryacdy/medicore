/** A union type: the value can only be one of these four strings (like a Java enum). */
export type Role = 'ADMIN' | 'DOCTOR' | 'RECEPTIONIST' | 'PATIENT';

export interface LoginRequest {
  email: string;
  password: string;
}

export interface RegisterRequest {
  firstName: string;
  lastName: string;
  email: string;
  password: string;
  dateOfBirth: string; // ISO date "yyyy-MM-dd"
  gender: Gender;
  phone: string;
}

/** Mirrors CurrentUserResponse.java */
export interface CurrentUser {
  id: number;
  email: string;
  fullName: string;
  roles: Role[];
  patientId: number | null;
  doctorId: number | null;
}

/** Mirrors LoginResponse.java */
export interface LoginResponse {
  accessToken: string;
  tokenType: string;
  expiresAt: string; // ISO instant
  user: CurrentUser;
}

export type Gender = 'FEMALE' | 'MALE' | 'OTHER' | 'PREFER_NOT_TO_SAY';

export const GENDER_LABELS: Record<Gender, string> = {
  FEMALE: 'Female',
  MALE: 'Male',
  OTHER: 'Other',
  PREFER_NOT_TO_SAY: 'Prefer not to say',
};
