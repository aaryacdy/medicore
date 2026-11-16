import { Routes } from '@angular/router';
import { Shell } from './core/layout/shell/shell';
import { authGuard } from './guards/auth.guard';
import { guestGuard, roleGuard } from './guards/role.guard';
import { Role } from './models/auth.model';

const STAFF: Role[] = ['ADMIN', 'RECEPTIONIST', 'DOCTOR'];
const FRONT_DESK: Role[] = ['ADMIN', 'RECEPTIONIST'];
const ADMIN: Role[] = ['ADMIN'];

/**
 * Route table. `loadComponent` = LAZY LOADING: each page's code is downloaded only when
 * the user first visits it, which keeps the initial bundle small.
 */
export const routes: Routes = [
  {
    path: 'login',
    canActivate: [guestGuard],
    title: 'Sign in | MediCore',
    loadComponent: () => import('./features/auth/login/login').then((m) => m.Login),
  },
  {
    path: 'register',
    canActivate: [guestGuard],
    title: 'Create account | MediCore',
    loadComponent: () => import('./features/auth/register/register').then((m) => m.Register),
  },
  {
    // Everything below is inside the sidebar layout and requires login
    path: '',
    component: Shell,
    canActivate: [authGuard],
    canActivateChild: [roleGuard],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'dashboard' },
      {
        path: 'dashboard',
        data: { roles: STAFF },
        title: 'Dashboard | MediCore',
        loadComponent: () => import('./features/dashboard/dashboard').then((m) => m.Dashboard),
      },
      {
        path: 'patients',
        data: { roles: STAFF },
        children: [
          {
            path: '',
            title: 'Patients | MediCore',
            loadComponent: () => import('./features/patients/patient-list/patient-list').then((m) => m.PatientList),
          },
          {
            path: 'new',
            data: { roles: FRONT_DESK },
            title: 'Register patient | MediCore',
            loadComponent: () => import('./features/patients/patient-form/patient-form').then((m) => m.PatientForm),
          },
          {
            path: ':id',
            title: 'Patient | MediCore',
            loadComponent: () =>
              import('./features/patients/patient-detail/patient-detail').then((m) => m.PatientDetail),
          },
          {
            path: ':id/edit',
            data: { roles: FRONT_DESK },
            title: 'Edit patient | MediCore',
            loadComponent: () => import('./features/patients/patient-form/patient-form').then((m) => m.PatientForm),
          },
        ],
      },
      {
        path: 'doctors',
        children: [
          {
            path: '',
            title: 'Doctors | MediCore',
            loadComponent: () => import('./features/doctors/doctor-list/doctor-list').then((m) => m.DoctorList),
          },
          {
            path: 'new',
            data: { roles: ADMIN },
            title: 'Register doctor | MediCore',
            loadComponent: () => import('./features/doctors/doctor-form/doctor-form').then((m) => m.DoctorForm),
          },
          {
            path: ':id/edit',
            data: { roles: ADMIN },
            title: 'Edit doctor | MediCore',
            loadComponent: () => import('./features/doctors/doctor-form/doctor-form').then((m) => m.DoctorForm),
          },
        ],
      },
      {
        path: 'appointments',
        children: [
          {
            path: '',
            title: 'Appointments | MediCore',
            loadComponent: () =>
              import('./features/appointments/appointment-list/appointment-list').then((m) => m.AppointmentList),
          },
          {
            path: 'new',
            data: { roles: FRONT_DESK },
            title: 'Book appointment | MediCore',
            loadComponent: () =>
              import('./features/appointments/appointment-form/appointment-form').then((m) => m.AppointmentForm),
          },
          {
            path: ':id/edit',
            data: { roles: FRONT_DESK },
            title: 'Reschedule appointment | MediCore',
            loadComponent: () =>
              import('./features/appointments/appointment-form/appointment-form').then((m) => m.AppointmentForm),
          },
        ],
      },
      {
        path: 'users',
        data: { roles: ADMIN },
        title: 'Users | MediCore',
        loadComponent: () => import('./features/users/user-list/user-list').then((m) => m.UserList),
      },
      {
        path: 'profile',
        title: 'My profile | MediCore',
        loadComponent: () => import('./features/profile/profile').then((m) => m.Profile),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
