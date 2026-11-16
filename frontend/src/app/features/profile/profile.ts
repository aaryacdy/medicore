import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { RouterLink } from '@angular/router';
import { GENDER_LABELS } from '../../models/auth.model';
import { Patient } from '../../models/patient.model';
import { AuthService } from '../../services/auth.service';
import { PatientService } from '../../services/patient.service';
import { PageHeader } from '../../shared/components/page-header/page-header';

/** The logged-in user's own account; patients also see their patient record (GET /api/patients/me). */
@Component({
  selector: 'app-profile',
  imports: [DatePipe, RouterLink, MatButtonModule, MatIconModule, PageHeader],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-page-header title="My profile" subtitle="Your account details." />
    @if (user(); as u) {
      <section class="card">
        <h2 class="card-title">Account</h2>
        <dl>
          <dt>Name</dt><dd>{{ u.fullName }}</dd>
          <dt>Email</dt><dd>{{ u.email }}</dd>
          <dt>Role</dt><dd>{{ u.roles.join(', ') }}</dd>
        </dl>
        <p class="muted note">
          Your session ends automatically when the access token expires.
          To change account details, please contact an administrator.
        </p>
      </section>
    }
    @if (patient(); as p) {
      <section class="card">
        <h2 class="card-title">Patient record · {{ p.patientNumber }}</h2>
        <dl>
          <dt>Date of birth</dt><dd>{{ p.dateOfBirth | date: 'd MMMM yyyy' }}</dd>
          <dt>Gender</dt><dd>{{ genderLabels[p.gender] }}</dd>
          <dt>Phone</dt><dd>{{ p.phone }}</dd>
          <dt>Address</dt><dd>{{ p.addressLine ?? '—' }} {{ p.city }} {{ p.postcode }}</dd>
        </dl>
        <a mat-stroked-button routerLink="/appointments"><mat-icon>event_note</mat-icon> My appointments</a>
      </section>
    }
  `,
  styles: `
    section { margin-bottom: 16px; max-width: 720px; }
    dl { display: grid; grid-template-columns: 140px 1fr; gap: 10px 12px; margin: 0 0 16px; }
    dt { color: var(--mc-text-muted); font-size: 0.85rem; }
    dd { margin: 0; }
    .note { font-size: 0.85rem; }
  `,
})
export class Profile {
  private readonly authService = inject(AuthService);
  readonly user = this.authService.currentUser;
  readonly genderLabels = GENDER_LABELS;
  readonly patient = signal<Patient | null>(null);
  readonly isPatient = computed(() => this.authService.hasAnyRole('PATIENT'));

  constructor() {
    if (this.isPatient()) {
      inject(PatientService).getMine().subscribe({ next: (patient) => this.patient.set(patient), error: () => undefined });
    }
  }
}
