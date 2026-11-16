import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { appointment } from '../testing/test-data';
import { AppointmentService } from './appointment.service';

describe('AppointmentService', () => {
  let service: AppointmentService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(AppointmentService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('updateStatus PATCHes /status with the new status and reason', () => {
    service.updateStatus(10, { status: 'CANCELLED', cancellationReason: 'Feeling better' }).subscribe();

    const request = http.expectOne('/api/appointments/10/status');
    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual({ status: 'CANCELLED', cancellationReason: 'Feeling better' });
    request.flush(appointment({ status: 'CANCELLED' }));
  });

  it('search passes date range and status filters and omits null doctorId', () => {
    service.search({ from: '2026-11-12', to: '2026-11-12', status: 'SCHEDULED', doctorId: null }).subscribe();

    const request = http.expectOne((req) => req.url === '/api/appointments');
    expect(request.request.params.get('from')).toBe('2026-11-12');
    expect(request.request.params.get('status')).toBe('SCHEDULED');
    expect(request.request.params.has('doctorId')).toBe(false);
    request.flush({ content: [], page: 0, size: 10, totalElements: 0, totalPages: 0, first: true, last: true });
  });

  it('surfaces a 409 conflict to the subscriber', () => {
    let status = 0;
    service
      .create({ patientId: 1, doctorId: 1, appointmentDate: '2026-11-20', startTime: '09:30', reason: 'x', notes: null })
      .subscribe({ error: (error) => (status = error.status) });

    http.expectOne('/api/appointments').flush(
      { status: 409, message: 'Dr Anika Patel already has an appointment at that time' },
      { status: 409, statusText: 'Conflict' },
    );
    expect(status).toBe(409);
  });
});
