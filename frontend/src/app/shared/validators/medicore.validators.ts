import { AbstractControl, ValidationErrors, ValidatorFn, Validators } from '@angular/forms';

/**
 * Custom validators. A validator is just a function: (control) → null (valid) or an error object.
 * The same rules exist on the server (Bean Validation) – the client copy only gives faster feedback.
 */

/** Mirrors the backend @ValidPhoneNumber: digits, spaces, +, -, brackets; 7–15 digits. */
export const phoneNumber: ValidatorFn = (control: AbstractControl): ValidationErrors | null => {
  const value = (control.value ?? '').toString().trim();
  if (!value) {
    return null; // "required" is a separate validator
  }
  const digits = value.replace(/\D/g, '').length;
  const allowed = /^\+?[0-9 ()-]+$/.test(value);
  return allowed && digits >= 7 && digits <= 15 ? null : { phoneNumber: true };
};

/** Date must be strictly before today (date of birth). */
export const pastDate: ValidatorFn = (control: AbstractControl): ValidationErrors | null => {
  const value = control.value as Date | null;
  if (!value) {
    return null;
  }
  const today = new Date();
  today.setHours(0, 0, 0, 0);
  return value.getTime() < today.getTime() ? null : { pastDate: true };
};

/** Mirrors the backend password rule: 8–72 chars with at least one letter and one number. */
export const strongPassword: ValidatorFn[] = [
  Validators.required,
  Validators.minLength(8),
  Validators.maxLength(72),
  Validators.pattern(/^(?=.*[A-Za-z])(?=.*\d).+$/),
];

/** UK GMC reference number: exactly 7 digits. */
export const gmcNumber: ValidatorFn = Validators.pattern(/^\d{7}$/);
