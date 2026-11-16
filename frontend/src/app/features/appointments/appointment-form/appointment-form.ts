import { ChangeDetectionStrategy, Component, computed, inject, input, numberAttribute, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatAutocompleteModule } from '@angular/material/autocomplete';
import { MatButtonModule } from '@angular/material/button';
import { MatChipsModule } from '@angular/material/chips';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { Router, RouterLink } from '@angular/router';
import { catchError, combineLatest, debounceTime, distinctUntilChanged, map, of, startWith, switchMap } from 'rxjs';
import { NotificationService } from '../../../core/services/notification.service';
import { Appointment } from '../../../models/appointment.model';
import { Doctor, TimeSlot } from '../../../models/doctor.model';
import { Patient } from '../../../models/patient.model';
import { AppointmentService } from '../../../services/appointment.service';
import { DoctorService } from '../../../services/doctor.service';
import { PatientService } from '../../../services/patient.service';
import { PageHeader } from '../../../shared/components/page-header/page-header';
import { ShortTimePipe } from '../../../shared/pipes/short-time.pipe';
import { fromIsoDate, shortTime, toIsoDate } from '../../../shared/utils/date.utils';

/**
 * Booking / rescheduling form – the most "reactive" page in the app.
 *
 *  1. Patient search box  → valueChanges → debounce → switchMap(search API) → suggestions
 *  2. Doctor + date chosen → combineLatest → switchMap(available-slots API) → slot chips
 *
 * switchMap cancels the previous HTTP call if the user changes the input again,
 * so a slow old response can never overwrite a newer one.
 */
@Component({
  selector: 'app-appointment-form',
  imports: [
    ReactiveFormsModule, RouterLink, MatFormFieldModule, MatInputModule, MatSelectModule, MatAutocompleteModule,
    MatDatepickerModule, MatChipsModule, MatButtonModule, MatIconModule, MatProgressBarModule, PageHeader, ShortTimePipe,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './appointment-form.html',
  styleUrl: './appointment-form.css',
})
export class AppointmentForm implements OnInit {
  private readonly appointmentService = inject(AppointmentService);
  private readonly patientService = inject(PatientService);
  private readonly doctorService = inject(DoctorService);
  private readonly notifications = inject(NotificationService);
  private readonly router = inject(Router);

  /** :id route param (edit mode) and optional ?patientId= / ?doctorId= query params. */
  readonly id = input(undefined, { transform: numberAttribute });
  readonly patientId = input(undefined, { transform: numberAttribute });
  readonly doctorId = input(undefined, { transform: numberAttribute });

  readonly isEdit = computed(() => !!this.id() && !Number.isNaN(this.id()));
  readonly minDate = new Date();
  readonly saving = signal(false);
  readonly loading = signal(false);
  readonly doctors = signal<Doctor[]>([]);
  readonly selectedPatient = signal<Patient | null>(null);
  /** When rescheduling, the current slot must stay selectable even though it is "booked" (by itself). */
  private readonly originalBooking = signal<Appointment | null>(null);

  readonly form = inject(FormBuilder).group({
    patientSearch: ['' as string | Patient],
    patientId: [null as number | null, Validators.required],
    doctorId: [null as number | null, Validators.required],
    appointmentDate: [null as Date | null, Validators.required],
    startTime: [null as string | null, Validators.required],
    reason: ['', [Validators.required, Validators.maxLength(500)]],
    notes: ['', Validators.maxLength(2000)],
  });

  /** 1. Patient autocomplete suggestions, as a signal. */
  readonly patientOptions = toSignal(
    this.form.controls.patientSearch.valueChanges.pipe(
      debounceTime(250),
      map((value) => (typeof value === 'string' ? value.trim() : '')),
      distinctUntilChanged(),
      switchMap((text) =>
        text.length < 2
          ? of([] as Patient[])
          : this.patientService.search({ q: text }, { size: 8 }).pipe(
              map((page) => page.content),
              catchError(() => of([] as Patient[])),
            ),
      ),
    ),
    { initialValue: [] as Patient[] },
  );

  /** 2. Free slots for the chosen doctor + date. */
  readonly slotsLoading = signal(false);
  readonly slots = signal<TimeSlot[]>([]);

  private readonly doctorIdValue = toSignal(this.form.controls.doctorId.valueChanges, { initialValue: null });
  readonly selectedDoctor = computed(() => this.doctors().find((d) => d.id === this.doctorIdValue()) ?? null);

  constructor() {
    this.doctorService.search({}, { size: 100, sort: 'lastName,asc' }).subscribe((page) => this.doctors.set(page.content));

    combineLatest([
      this.form.controls.doctorId.valueChanges.pipe(startWith(this.form.controls.doctorId.value)),
      this.form.controls.appointmentDate.valueChanges.pipe(startWith(this.form.controls.appointmentDate.value)),
    ])
      .pipe(
        switchMap(([doctorId, date]) => {
          if (!doctorId || !date) {
            return of([] as TimeSlot[]);
          }
          this.slotsLoading.set(true);
          return this.doctorService.availableSlots(doctorId, toIsoDate(date)).pipe(catchError(() => of([] as TimeSlot[])));
        }),
        takeUntilDestroyed(),
      )
      .subscribe((slots) => {
        this.slots.set(this.withOriginalSlot(slots));
        this.slotsLoading.set(false);
        // Clear the chosen time if it is no longer offered for the new doctor/date
        const chosen = this.form.controls.startTime.value;
        if (chosen && !this.slots().some((slot) => shortTime(slot.startTime) === chosen)) {
          this.form.controls.startTime.setValue(null);
        }
      });
  }

  ngOnInit(): void {
    if (this.isEdit()) {
      this.loadForEdit(this.id()!);
      return;
    }
    if (this.patientId()) {
      this.patientService.getById(this.patientId()!).subscribe((patient) => this.choosePatient(patient));
    }
    if (this.doctorId()) {
      this.form.controls.doctorId.setValue(this.doctorId()!);
    }
  }

  /** What the autocomplete shows in the input after a patient is picked. */
  displayPatient = (value: Patient | string | null): string =>
    value && typeof value === 'object' ? `${value.fullName} (${value.patientNumber})` : (value ?? '');

  choosePatient(patient: Patient): void {
    this.selectedPatient.set(patient);
    // The search control holds the Patient object; displayWith turns it into text for the input.
    this.form.patchValue({ patientId: patient.id, patientSearch: patient });
  }

  clearPatient(): void {
    this.selectedPatient.set(null);
    this.form.patchValue({ patientId: null, patientSearch: '' });
  }

  /** Disable dates on which the selected doctor does not work. */
  dateFilter = (date: Date | null): boolean => {
    const doctor = this.selectedDoctor();
    if (!date || !doctor) {
      return true;
    }
    const day = ['SUNDAY', 'MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY'][date.getDay()];
    return doctor.workingDays.includes(day as Doctor['workingDays'][number]);
  };

  selectSlot(slot: TimeSlot): void {
    this.form.controls.startTime.setValue(shortTime(slot.startTime));
    this.form.controls.startTime.markAsTouched();
  }

  isSelected(slot: TimeSlot): boolean {
    return this.form.controls.startTime.value === shortTime(slot.startTime);
  }

  save(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      if (!this.form.controls.patientId.value) {
        this.notifications.error('Please choose a patient from the suggestions');
      }
      return;
    }
    const v = this.form.getRawValue();
    const request = {
      patientId: v.patientId!,
      doctorId: v.doctorId!,
      appointmentDate: toIsoDate(v.appointmentDate!),
      startTime: v.startTime!,
      reason: v.reason!.trim(),
      notes: v.notes?.trim() || null,
    };
    this.saving.set(true);
    const call = this.isEdit()
      ? this.appointmentService.update(this.id()!, request)
      : this.appointmentService.create(request);
    call.subscribe({
      next: (appointment) => {
        this.notifications.success(
          `${this.isEdit() ? 'Rescheduled' : 'Booked'}: ${appointment.patientName} with ${appointment.doctorName}`,
        );
        this.router.navigate(['/appointments']);
      },
      error: (error: unknown) => {
        // A 409 here means someone else took the slot – refresh the slots so it disappears
        this.saving.set(false);
        this.notifications.error(error);
        this.form.controls.appointmentDate.setValue(this.form.controls.appointmentDate.value);
      },
    });
  }

  private loadForEdit(id: number): void {
    this.loading.set(true);
    this.appointmentService.getById(id).subscribe({
      next: (appointment) => {
        this.originalBooking.set(appointment);
        this.patientService.getById(appointment.patientId).subscribe((patient) => this.choosePatient(patient));
        this.form.patchValue({
          doctorId: appointment.doctorId,
          appointmentDate: fromIsoDate(appointment.appointmentDate),
          startTime: shortTime(appointment.startTime),
          reason: appointment.reason,
          notes: appointment.notes ?? '',
        });
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.notifications.error(error);
        this.router.navigate(['/appointments']);
      },
    });
  }

  private withOriginalSlot(slots: TimeSlot[]): TimeSlot[] {
    const original = this.originalBooking();
    const v = this.form.getRawValue();
    if (
      original &&
      v.doctorId === original.doctorId &&
      v.appointmentDate &&
      toIsoDate(v.appointmentDate) === original.appointmentDate &&
      !slots.some((slot) => slot.startTime === original.startTime)
    ) {
      return [...slots, { startTime: original.startTime, endTime: original.endTime }].sort((a, b) =>
        a.startTime.localeCompare(b.startTime),
      );
    }
    return slots;
  }
}
