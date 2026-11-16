import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { NotificationService } from '../../../core/services/notification.service';
import { DAYS_OF_WEEK, DayOfWeek, Doctor } from '../../../models/doctor.model';
import { DoctorService } from '../../../services/doctor.service';
import { shortTime } from '../../../shared/utils/date.utils';
import { timeRangeValidator } from '../doctor-form/doctor-form';

/** Lets a doctor (or admin) change working days and hours. Closes with the updated Doctor. */
@Component({
  selector: 'app-availability-dialog',
  imports: [
    ReactiveFormsModule, MatDialogModule, MatButtonModule, MatButtonToggleModule, MatFormFieldModule, MatInputModule,
    MatSelectModule,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <h2 mat-dialog-title>Availability – {{ doctor.fullName }}</h2>
    <form [formGroup]="form" (ngSubmit)="save()">
      <mat-dialog-content>
        <p class="muted">Working days</p>
        <mat-button-toggle-group formControlName="workingDays" multiple aria-label="Working days" class="days">
          @for (day of days; track day) {
            <mat-button-toggle [value]="day">{{ day.slice(0, 3) }}</mat-button-toggle>
          }
        </mat-button-toggle-group>
        @if (form.controls.workingDays.invalid && form.touched) {
          <p class="danger-text">Choose at least one day</p>
        }
        <div class="row">
          <mat-form-field>
            <mat-label>From</mat-label>
            <input matInput type="time" formControlName="availableFrom" />
          </mat-form-field>
          <mat-form-field>
            <mat-label>To</mat-label>
            <input matInput type="time" formControlName="availableTo" />
          </mat-form-field>
          <mat-form-field>
            <mat-label>Slot length</mat-label>
            <mat-select formControlName="consultationMinutes">
              @for (m of [10, 15, 20, 30, 45, 60]; track m) { <mat-option [value]="m">{{ m }} min</mat-option> }
            </mat-select>
          </mat-form-field>
        </div>
        @if (form.hasError('timeRange')) { <p class="danger-text">"From" must be before "To"</p> }
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button mat-button type="button" mat-dialog-close>Cancel</button>
        <button mat-flat-button type="submit" [disabled]="saving()">Save</button>
      </mat-dialog-actions>
    </form>
  `,
  styles: `
    .row { display: grid; grid-template-columns: 1fr 1fr 1fr; gap: 12px; margin-top: 16px; }
    .days { flex-wrap: wrap; }
    @media (max-width: 499.98px) { .row { grid-template-columns: 1fr; } }
  `,
})
export class AvailabilityDialog {
  private readonly doctorService = inject(DoctorService);
  private readonly notifications = inject(NotificationService);
  private readonly dialogRef = inject(MatDialogRef<AvailabilityDialog, Doctor>);
  readonly doctor = inject<Doctor>(MAT_DIALOG_DATA);

  readonly days = DAYS_OF_WEEK;
  readonly saving = signal(false);

  readonly form = inject(FormBuilder).nonNullable.group(
    {
      workingDays: [this.doctor.workingDays as DayOfWeek[], Validators.required],
      availableFrom: [shortTime(this.doctor.availableFrom), Validators.required],
      availableTo: [shortTime(this.doctor.availableTo), Validators.required],
      consultationMinutes: [this.doctor.consultationMinutes, Validators.required],
    },
    { validators: timeRangeValidator },
  );

  save(): void {
    if (this.form.invalid || this.form.controls.workingDays.value.length === 0) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    this.doctorService.updateAvailability(this.doctor.id, this.form.getRawValue()).subscribe({
      next: (updated) => this.dialogRef.close(updated),
      error: (error: unknown) => {
        this.saving.set(false);
        this.notifications.error(error);
      },
    });
  }
}
