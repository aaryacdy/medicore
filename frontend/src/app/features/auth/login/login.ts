import { ChangeDetectionStrategy, Component, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../../services/auth.service';
import { errorMessage } from '../../../shared/utils/error.utils';

/**
 * Login page – a REACTIVE FORM example.
 *
 * The form model lives in TypeScript (FormBuilder below), and the template binds to it
 * with [formGroup] / formControlName. Validation rules are plain functions (Validators.*),
 * so they are easy to unit test without a browser.
 */
@Component({
  selector: 'app-login',
  imports: [
    ReactiveFormsModule, RouterLink, MatFormFieldModule, MatInputModule, MatButtonModule, MatIconModule,
    MatProgressSpinnerModule,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './login.html',
  styleUrl: '../auth-layout.css',
})
export class Login {
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);

  /** Query params arrive as inputs thanks to withComponentInputBinding(). */
  readonly returnUrl = input<string>();
  readonly reason = input<string>();

  readonly submitting = signal(false);
  readonly errorText = signal<string | null>(null);
  readonly hidePassword = signal(true);

  /** nonNullable: reset() restores '' instead of null, so values are always strings. */
  readonly form = inject(FormBuilder).nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required]],
  });

  submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched(); // show the red error messages
      return;
    }
    this.submitting.set(true);
    this.errorText.set(null);

    this.authService.login(this.form.getRawValue()).subscribe({
      next: () => {
        this.submitting.set(false);
        this.router.navigateByUrl(this.returnUrl() || this.authService.homeRoute());
      },
      error: (error: unknown) => {
        this.submitting.set(false);
        this.errorText.set(errorMessage(error, 'Sign-in failed'));
      },
    });
  }
}
