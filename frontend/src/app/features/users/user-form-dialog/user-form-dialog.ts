import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { NotificationService } from '../../../core/services/notification.service';
import { Doctor } from '../../../models/doctor.model';
import { CreateUserRequest, UserAccount } from '../../../models/user.model';
import { DoctorService } from '../../../services/doctor.service';
import { UserService } from '../../../services/user.service';
import { strongPassword } from '../../../shared/validators/medicore.validators';

/** ADMIN creates staff accounts. A DOCTOR account must be linked to an existing doctor profile. */
@Component({
  selector: 'app-user-form-dialog',
  imports: [ReactiveFormsModule, MatDialogModule, MatButtonModule, MatFormFieldModule, MatInputModule, MatSelectModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <h2 mat-dialog-title>New staff account</h2>
    <form [formGroup]="form" (ngSubmit)="save()">
      <mat-dialog-content class="fields">
        <mat-form-field>
          <mat-label>Full name</mat-label>
          <input matInput formControlName="fullName" />
          @if (form.controls.fullName.invalid) { <mat-error>Name is required</mat-error> }
        </mat-form-field>
        <mat-form-field>
          <mat-label>Email</mat-label>
          <input matInput type="email" formControlName="email" />
          @if (form.controls.email.invalid) { <mat-error>Enter a valid email address</mat-error> }
        </mat-form-field>
        <mat-form-field>
          <mat-label>Temporary password</mat-label>
          <input matInput type="password" formControlName="password" autocomplete="new-password" />
          <mat-hint>8+ characters with a letter and a number</mat-hint>
          @if (form.controls.password.invalid) { <mat-error>8+ characters with a letter and a number</mat-error> }
        </mat-form-field>
        <mat-form-field>
          <mat-label>Role</mat-label>
          <mat-select formControlName="role">
            <mat-option value="RECEPTIONIST">Receptionist</mat-option>
            <mat-option value="DOCTOR">Doctor</mat-option>
            <mat-option value="ADMIN">Administrator</mat-option>
          </mat-select>
        </mat-form-field>
        @if (role() === 'DOCTOR') {
          <mat-form-field>
            <mat-label>Doctor profile</mat-label>
            <mat-select formControlName="doctorId">
              @for (doctor of unlinkedDoctors(); track doctor.id) {
                <mat-option [value]="doctor.id">{{ doctor.fullName }} – {{ doctor.specialisation }}</mat-option>
              } @empty {
                <mat-option disabled>All doctors already have accounts</mat-option>
              }
            </mat-select>
            <mat-hint>Create the doctor in the Doctors page first</mat-hint>
          </mat-form-field>
        }
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button mat-button type="button" mat-dialog-close>Cancel</button>
        <button mat-flat-button type="submit" [disabled]="saving()">Create account</button>
      </mat-dialog-actions>
    </form>
  `,
  styles: `.fields { display: flex; flex-direction: column; gap: 8px; min-width: min(420px, 80vw); }`,
})
export class UserFormDialog {
  private readonly userService = inject(UserService);
  private readonly notifications = inject(NotificationService);
  private readonly dialogRef = inject(MatDialogRef<UserFormDialog, UserAccount>);

  readonly saving = signal(false);
  readonly unlinkedDoctors = signal<Doctor[]>([]);

  readonly form = inject(FormBuilder).group({
    fullName: ['', [Validators.required, Validators.maxLength(150)]],
    email: ['', [Validators.required, Validators.email]],
    password: ['', strongPassword],
    role: ['RECEPTIONIST' as CreateUserRequest['role'], Validators.required],
    doctorId: [null as number | null],
  });

  readonly role = toSignal(this.form.controls.role.valueChanges, { initialValue: this.form.controls.role.value });

  constructor() {
    inject(DoctorService)
      .search({}, { size: 100, sort: 'lastName,asc' })
      .subscribe((page) => this.unlinkedDoctors.set(page.content.filter((d) => !d.hasLoginAccount)));
  }

  save(): void {
    const v = this.form.getRawValue();
    if (this.form.invalid || (v.role === 'DOCTOR' && !v.doctorId)) {
      this.form.markAllAsTouched();
      if (v.role === 'DOCTOR' && !v.doctorId) {
        this.notifications.error('Choose the doctor profile this account belongs to');
      }
      return;
    }
    this.saving.set(true);
    this.userService
      .create({
        fullName: v.fullName!.trim(),
        email: v.email!.trim(),
        password: v.password!,
        role: v.role!,
        doctorId: v.role === 'DOCTOR' ? v.doctorId : null,
      })
      .subscribe({
        next: (user) => this.dialogRef.close(user),
        error: (error: unknown) => {
          this.saving.set(false);
          this.notifications.error(error);
        },
      });
  }
}
