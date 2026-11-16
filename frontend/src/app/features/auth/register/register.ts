import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { Router, RouterLink } from '@angular/router';
import { GENDER_LABELS, Gender } from '../../../models/auth.model';
import { AuthService } from '../../../services/auth.service';
import { toIsoDate } from '../../../shared/utils/date.utils';
import { errorMessage } from '../../../shared/utils/error.utils';
import { pastDate, phoneNumber, strongPassword } from '../../../shared/validators/medicore.validators';

/** Patient self-registration. Always creates a PATIENT account on the server. */
@Component({
  selector: 'app-register',
  imports: [
    ReactiveFormsModule, RouterLink, MatFormFieldModule, MatInputModule, MatButtonModule, MatIconModule,
    MatSelectModule, MatDatepickerModule, MatProgressSpinnerModule,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './register.html',
  styleUrl: '../auth-layout.css',
})
export class Register {
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);

  readonly genders = Object.entries(GENDER_LABELS) as [Gender, string][];
  readonly maxDob = new Date();
  readonly submitting = signal(false);
  readonly errorText = signal<string | null>(null);

  readonly form = inject(FormBuilder).group({
    firstName: ['', [Validators.required, Validators.maxLength(100)]],
    lastName: ['', [Validators.required, Validators.maxLength(100)]],
    email: ['', [Validators.required, Validators.email]],
    password: ['', strongPassword],
    dateOfBirth: [null as Date | null, [Validators.required, pastDate]],
    gender: [null as Gender | null, Validators.required],
    phone: ['', [Validators.required, phoneNumber]],
  });

  submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const value = this.form.getRawValue();
    this.submitting.set(true);
    this.errorText.set(null);

    this.authService
      .register({
        firstName: value.firstName!.trim(),
        lastName: value.lastName!.trim(),
        email: value.email!.trim(),
        password: value.password!,
        dateOfBirth: toIsoDate(value.dateOfBirth!),
        gender: value.gender!,
        phone: value.phone!.trim(),
      })
      .subscribe({
        next: () => this.router.navigateByUrl('/appointments'),
        error: (error: unknown) => {
          this.submitting.set(false);
          this.errorText.set(errorMessage(error, 'Registration failed'));
        },
      });
  }
}
