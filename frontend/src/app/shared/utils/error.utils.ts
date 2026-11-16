import { HttpErrorResponse } from '@angular/common/http';
import { ApiError } from '../../models/api-error.model';

/**
 * Turns any HTTP error into a short message for the user.
 * The backend's ApiError.message is already human-friendly, so we prefer it.
 */
export function errorMessage(error: unknown, fallback = 'Something went wrong. Please try again.'): string {
  if (error instanceof HttpErrorResponse) {
    if (error.status === 0) {
      return 'Cannot reach the server. Check that the backend is running.';
    }
    const body = error.error as Partial<ApiError> | null;
    if (body?.fieldErrors?.length) {
      return body.fieldErrors.map((fieldError) => `${fieldError.field}: ${fieldError.message}`).join('; ');
    }
    if (body?.message) {
      return body.message;
    }
  }
  return fallback;
}
