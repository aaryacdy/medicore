import { Gender } from './auth.model';

/** Mirrors PatientResponse.java */
export interface Patient {
  id: number;
  patientNumber: string;
  firstName: string;
  lastName: string;
  fullName: string;
  dateOfBirth: string;
  age: number;
  gender: Gender;
  email: string | null;
  phone: string;
  addressLine: string | null;
  city: string | null;
  postcode: string | null;
  emergencyContactName: string | null;
  emergencyContactPhone: string | null;
  hasLoginAccount: boolean;
  createdAt: string;
  updatedAt: string;
}

/** Mirrors PatientRequest.java – the body for create/update. */
export interface PatientRequest {
  firstName: string;
  lastName: string;
  dateOfBirth: string;
  gender: Gender;
  email: string | null;
  phone: string;
  addressLine: string | null;
  city: string | null;
  postcode: string | null;
  emergencyContactName: string | null;
  emergencyContactPhone: string | null;
}

export interface PatientSearch {
  q?: string;
  gender?: Gender | '';
}
