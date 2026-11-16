import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { patient } from '../testing/test-data';
import { PatientService } from './patient.service';

describe('PatientService', () => {
  let service: PatientService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(PatientService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('search sends only the non-empty filters as query parameters', () => {
    service.search({ q: 'bennett', gender: '' }, { page: 2, size: 25, sort: 'lastName,asc' }).subscribe();

    const request = http.expectOne((req) => req.url === '/api/patients');
    expect(request.request.method).toBe('GET');
    expect(request.request.params.get('q')).toBe('bennett');
    expect(request.request.params.get('page')).toBe('2');
    expect(request.request.params.get('size')).toBe('25');
    expect(request.request.params.get('sort')).toBe('lastName,asc');
    expect(request.request.params.has('gender')).toBe(false); // empty filter omitted
    request.flush({ content: [patient()], page: 2, size: 25, totalElements: 51, totalPages: 3, first: false, last: true });
  });

  it('create POSTs the request body and returns the saved patient', () => {
    let savedId = 0;
    const body = {
      firstName: 'Olivia', lastName: 'Bennett', dateOfBirth: '1990-04-12', gender: 'FEMALE' as const,
      email: null, phone: '07700 900001', addressLine: null, city: null, postcode: null,
      emergencyContactName: null, emergencyContactPhone: null,
    };
    service.create(body).subscribe((saved) => (savedId = saved.id));

    const request = http.expectOne('/api/patients');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(body);
    request.flush(patient({ id: 42 }));
    expect(savedId).toBe(42);
  });

  it('delete sends DELETE /api/patients/{id}', () => {
    service.delete(7).subscribe();
    const request = http.expectOne('/api/patients/7');
    expect(request.request.method).toBe('DELETE');
    request.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('history requests the appointments sub-resource', () => {
    service.history(3, { page: 0, size: 5 }).subscribe();
    const request = http.expectOne((req) => req.url === '/api/patients/3/appointments');
    expect(request.request.params.get('size')).toBe('5');
    request.flush({ content: [], page: 0, size: 5, totalElements: 0, totalPages: 0, first: true, last: true });
  });
});
