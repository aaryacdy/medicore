import { ChangeDetectionStrategy, Component, computed, inject, input, numberAttribute, OnInit, signal } from '@angular/core';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, ValidatorFn, Validators } from '@angular/forms';
import { MatAutocompleteModule } from '@angular/material/autocomplete';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { Router, RouterLink } from '@angular/router';
import { NotificationService } from '../../../core/services/notification.service';
import { DAYS_OF_WEEK, DayOfWeek, DoctorRequest } from '../../../models/doctor.model';
import { DoctorService } from '../../../services/doctor.service';
import { PageHeader } from '../../../shared/components/page-header/page-header';
import { shortTime } from '../../../shared/utils/date.utils';
import { gmcNumber, phoneNumber } from '../../../shared/validators/medicore.validators';

/** CROSS-FIELD validator: attached to the whole group because it compares two controls. */
export const timeRangeValidator: ValidatorFn = (group: AbstractControl): ValidationErrors | null => {
  const from = group.get('availableFrom')?.value as string;
  const to = group.get('availableTo')?.value as string;
  return from && to && from >= to ? { timeRange: true } : null; // "HH:mm" strings compare correctly
};

const COMMON_SPECIALISATIONS = [
  'General Practice', 'Cardiology', 'Dermatology', 'Orthopaedics', 'Paediatrics', 'Neurology', 'Psychiatry',
  'Obstetrics & Gynaecology', 'Ophthalmology', 'ENT',
];

@Component({
  selector: 'app-doctor-form',
  imports: [
    ReactiveFormsModule, RouterLink, MatFormFieldModule, MatInputModule, MatSelectModule, MatButtonModule,
    MatButtonToggleModule, MatIconModule, MatProgressBarModule, MatAutocompleteModule, PageHeader,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './doctor-form.html',
})
export class DoctorForm implements OnInit {
  private readonly doctorService = inject(DoctorService);
  private readonly notifications = inject(NotificationService);
  private readonly router = inject(Router);

  readonly id = input(undefined, { transform: numberAttribute });
  readonly isEdit = computed(() => !!this.id() && !Number.isNaN(this.id()));
  readonly days = DAYS_OF_WEEK;
  readonly specialisationOptions = COMMON_SPECIALISATIONS;
  readonly loading = signal(false);
  readonly saving = signal(false);

  readonly form = inject(FormBuilder).nonNullable.group(
    {
      firstName: ['', [Validators.required, Validators.maxLength(100)]],
      lastName: ['', [Validators.required, Validators.maxLength(100)]],
      email: ['', [Validators.required, Validators.email]],
      phone: ['', phoneNumber],
      specialisation: ['', [Validators.required, Validators.maxLength(100)]],
      gmcNumber: ['', [Validators.required, gmcNumber]],
      workingDays: [['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY'] as DayOfWeek[], Validators.required],
      availableFrom: ['09:00', Validators.required],
      availableTo: ['17:00', Validators.required],
      consultationMinutes: [30, [Validators.required, Validators.min(10), Validators.max(120)]],
    },
    { validators: timeRangeValidator },
  );

  ngOnInit(): void {
    if (!this.isEdit()) {
      return;
    }
    this.loading.set(true);
    this.doctorService.getById(this.id()!).subscribe({
      next: (doctor) => {
        this.form.patchValue({
          ...doctor,
          phone: doctor.phone ?? '',
          availableFrom: shortTime(doctor.availableFrom),
          availableTo: shortTime(doctor.availableTo),
        });
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.notifications.error(error);
        this.router.navigate(['/doctors']);
      },
    });
  }

  save(): void {
    if (this.form.invalid || this.form.controls.workingDays.value.length === 0) {
      this.form.markAllAsTouched();
      return;
    }
    const value = this.form.getRawValue();
    const request: DoctorRequest = { ...value, phone: value.phone.trim() || null };
    this.saving.set(true);
    const call = this.isEdit() ? this.doctorService.update(this.id()!, request) : this.doctorService.create(request);
    call.subscribe({
      next: (doctor) => {
        this.notifications.success(this.isEdit() ? 'Doctor updated' : `${doctor.fullName} registered`);
        this.router.navigate(['/doctors']);
      },
      error: (error: unknown) => {
        this.saving.set(false);
        this.notifications.error(error);
      },
    });
  }
}
