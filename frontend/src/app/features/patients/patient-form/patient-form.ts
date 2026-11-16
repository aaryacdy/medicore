import { ChangeDetectionStrategy, Component, computed, inject, input, numberAttribute, OnInit, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { Router, RouterLink } from '@angular/router';
import { NotificationService } from '../../../core/services/notification.service';
import { GENDER_LABELS, Gender } from '../../../models/auth.model';
import { Patient, PatientRequest } from '../../../models/patient.model';
import { PatientService } from '../../../services/patient.service';
import { PageHeader } from '../../../shared/components/page-header/page-header';
import { fromIsoDate, toIsoDate } from '../../../shared/utils/date.utils';
import { pastDate, phoneNumber } from '../../../shared/validators/medicore.validators';

/**
 * Create AND edit form for a patient (one component, two routes):
 *   /patients/new       → id input is undefined → create mode
 *   /patients/42/edit   → id input is 42        → edit mode (form pre-filled)
 */
@Component({
  selector: 'app-patient-form',
  imports: [
    ReactiveFormsModule, RouterLink, MatFormFieldModule, MatInputModule, MatSelectModule, MatDatepickerModule,
    MatButtonModule, MatIconModule, MatProgressBarModule, PageHeader,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './patient-form.html',
})
export class PatientForm implements OnInit {
  private readonly patientService = inject(PatientService);
  private readonly notifications = inject(NotificationService);
  private readonly router = inject(Router);

  /** Route param :id (numberAttribute converts "42" → 42). */
  readonly id = input(undefined, { transform: numberAttribute });

  readonly isEdit = computed(() => !!this.id() && !Number.isNaN(this.id()));
  readonly genders = Object.entries(GENDER_LABELS) as [Gender, string][];
  readonly maxDob = new Date();
  readonly loading = signal(false);
  readonly saving = signal(false);

  readonly form = inject(FormBuilder).group({
    firstName: ['', [Validators.required, Validators.maxLength(100)]],
    lastName: ['', [Validators.required, Validators.maxLength(100)]],
    dateOfBirth: [null as Date | null, [Validators.required, pastDate]],
    gender: [null as Gender | null, Validators.required],
    email: ['', [Validators.email, Validators.maxLength(255)]],
    phone: ['', [Validators.required, phoneNumber]],
    addressLine: ['', Validators.maxLength(255)],
    city: ['', Validators.maxLength(100)],
    postcode: ['', Validators.maxLength(20)],
    emergencyContactName: ['', Validators.maxLength(150)],
    emergencyContactPhone: ['', phoneNumber],
  });

  ngOnInit(): void {
    // Inputs are available in ngOnInit (not in the constructor)
    if (this.isEdit()) {
      this.loading.set(true);
      this.patientService.getById(this.id()!).subscribe({
        next: (patient) => {
          this.fill(patient);
          this.loading.set(false);
        },
        error: (error: unknown) => {
          this.loading.set(false);
          this.notifications.error(error);
          this.router.navigate(['/patients']);
        },
      });
    }
  }

  save(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    const request = this.toRequest();
    const call = this.isEdit()
      ? this.patientService.update(this.id()!, request)
      : this.patientService.create(request);

    call.subscribe({
      next: (patient) => {
        this.notifications.success(this.isEdit() ? 'Patient updated' : `Patient ${patient.fullName} registered`);
        this.router.navigate(['/patients', patient.id]);
      },
      error: (error: unknown) => {
        this.saving.set(false);
        this.notifications.error(error);
      },
    });
  }

  private fill(patient: Patient): void {
    // patchValue only sets the listed controls; setValue would require every control
    this.form.patchValue({
      firstName: patient.firstName,
      lastName: patient.lastName,
      dateOfBirth: fromIsoDate(patient.dateOfBirth),
      gender: patient.gender,
      email: patient.email ?? '',
      phone: patient.phone,
      addressLine: patient.addressLine ?? '',
      city: patient.city ?? '',
      postcode: patient.postcode ?? '',
      emergencyContactName: patient.emergencyContactName ?? '',
      emergencyContactPhone: patient.emergencyContactPhone ?? '',
    });
  }

  /** Converts form values (Date objects, empty strings) to the JSON the API expects. */
  private toRequest(): PatientRequest {
    const v = this.form.getRawValue();
    const blankToNull = (value: string | null) => (value && value.trim() ? value.trim() : null);
    return {
      firstName: v.firstName!.trim(),
      lastName: v.lastName!.trim(),
      dateOfBirth: toIsoDate(v.dateOfBirth!),
      gender: v.gender!,
      email: blankToNull(v.email),
      phone: v.phone!.trim(),
      addressLine: blankToNull(v.addressLine),
      city: blankToNull(v.city),
      postcode: blankToNull(v.postcode),
      emergencyContactName: blankToNull(v.emergencyContactName),
      emergencyContactPhone: blankToNull(v.emergencyContactPhone),
    };
  }
}
