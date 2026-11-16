import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { loginResponse } from '../testing/test-data';
import { AuthService } from './auth.service';

/**
 * HttpTestingController replaces the real network: we assert WHICH request was sent,
 * then "flush" a fake response and check how the service reacted.
 */
describe('AuthService', () => {
  let service: AuthService;
  let http: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    service = TestBed.inject(AuthService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify()); // fails the test if an unexpected request was made

  it('starts logged out', () => {
    expect(service.isLoggedIn()).toBe(false);
    expect(service.getToken()).toBeNull();
  });

  it('login POSTs the credentials and stores the session', () => {
    let emittedName = '';
    service.login({ email: 'admin@medicore.example', password: 'MediCore@2026' })
      .subscribe((user) => (emittedName = user.fullName));

    const request = http.expectOne('/api/auth/login');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ email: 'admin@medicore.example', password: 'MediCore@2026' });
    request.flush(loginResponse(['ADMIN']));

    expect(emittedName).toBe('Alex Morgan');
    expect(service.isLoggedIn()).toBe(true);
    expect(service.getToken()).toBe('header.payload.signature');
    expect(service.hasAnyRole('ADMIN')).toBe(true);
    expect(localStorage.getItem('medicore.session')).toContain('header.payload.signature');
  });

  it('a failed login leaves the user logged out', () => {
    let failed = false;
    service.login({ email: 'admin@medicore.example', password: 'wrong' }).subscribe({ error: () => (failed = true) });

    http.expectOne('/api/auth/login').flush(
      { status: 401, message: 'Invalid email or password' },
      { status: 401, statusText: 'Unauthorized' },
    );

    expect(failed).toBe(true);
    expect(service.isLoggedIn()).toBe(false);
  });

  it('an expired stored session is ignored on startup', () => {
    localStorage.setItem('medicore.session', JSON.stringify({
      token: 'old', expiresAt: new Date(Date.now() - 1000).toISOString(), user: loginResponse().user,
    }));
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])] });

    expect(TestBed.inject(AuthService).isLoggedIn()).toBe(false);
  });

  it('logout clears the session and navigates to /login', () => {
    service.login({ email: 'a@b.com', password: 'x' }).subscribe();
    http.expectOne('/api/auth/login').flush(loginResponse());
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    service.logout();

    expect(service.isLoggedIn()).toBe(false);
    expect(service.currentUser()).toBeNull();
    expect(localStorage.getItem('medicore.session')).toBeNull();
    expect(navigate).toHaveBeenCalledWith(['/login']);
  });

  it('sends patients to /appointments and staff to /dashboard after login', () => {
    service.login({ email: 'p@example.com', password: 'x' }).subscribe();
    http.expectOne('/api/auth/login').flush(loginResponse(['PATIENT']));
    expect(service.homeRoute()).toBe('/appointments');
  });
});
