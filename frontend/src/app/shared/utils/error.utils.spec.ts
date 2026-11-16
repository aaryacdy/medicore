import { HttpErrorResponse } from '@angular/common/http';
import { errorMessage } from './error.utils';

describe('errorMessage', () => {
  it('uses the backend ApiError message', () => {
    const error = new HttpErrorResponse({
      status: 409,
      error: { status: 409, message: 'Dr Anika Patel already has an appointment at that time', fieldErrors: [] },
    });
    expect(errorMessage(error)).toBe('Dr Anika Patel already has an appointment at that time');
  });

  it('lists field validation errors', () => {
    const error = new HttpErrorResponse({
      status: 400,
      error: {
        message: 'Validation failed',
        fieldErrors: [
          { field: 'email', message: 'must be a well-formed email address' },
          { field: 'phone', message: 'must be a valid phone number' },
        ],
      },
    });
    expect(errorMessage(error)).toBe('email: must be a well-formed email address; phone: must be a valid phone number');
  });

  it('explains status 0 as a connectivity problem', () => {
    expect(errorMessage(new HttpErrorResponse({ status: 0 }))).toContain('Cannot reach the server');
  });

  it('falls back to a generic message for unknown errors', () => {
    expect(errorMessage(new Error('boom'), 'Fallback')).toBe('Fallback');
  });
});
