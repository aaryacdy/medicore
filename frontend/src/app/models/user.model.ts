import { Role } from './auth.model';

/** Mirrors UserResponse.java (no password field exists – by design). */
export interface UserAccount {
  id: number;
  email: string;
  fullName: string;
  roles: Role[];
  active: boolean;
  lastLoginAt: string | null;
  createdAt: string;
}

export interface CreateUserRequest {
  fullName: string;
  email: string;
  password: string;
  role: Exclude<Role, 'PATIENT'>;
  doctorId: number | null;
}

export interface AuditLog {
  id: number;
  actorEmail: string;
  action: string;
  entityType: string;
  entityId: number | null;
  details: string | null;
  createdAt: string;
}
