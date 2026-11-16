import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { AuthService } from '../services/auth.service';
import { authInterceptor } from './auth.interceptor';

describe('authInterceptor', () => {
  let http: HttpClient;
  let controller: HttpTestingController;
  let token: string | null;
  const logout = vi.fn();

  beforeEach(() => {
    token = 'valid.jwt.token';
    logout.mockReset();
    TestBed.configureTestingModule({
      providers: [
        // Register the interceptor exactly as app.config.ts does
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        provideRouter([]),
        // A fake AuthService – we only need getToken() and logout()
        { provide: AuthService, useValue: { getToken: () => token, logout } },
      ],
    });
    http = TestBed.inject(HttpClient);
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  it('adds the Bearer token to API requests', () => {
    http.get('/api/patients').subscribe();
    const request = controller.expectOne('/api/patients');
    expect(request.request.headers.get('Authorization')).toBe('Bearer valid.jwt.token');
    request.flush({});
  });

  it('does NOT send the token to third-party URLs', () => {
    http.get('https://example.com/data.json').subscribe();
    const request = controller.expectOne('https://example.com/data.json');
    expect(request.request.headers.has('Authorization')).toBe(false);
    request.flush({});
  });

  it('sends no Authorization header when logged out', () => {
    token = null;
    http.get('/api/doctors').subscribe();
    const request = controller.expectOne('/api/doctors');
    expect(request.request.headers.has('Authorization')).toBe(false);
    request.flush({});
  });

  it('on 401 clears the session and redirects to /login with a reason', () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    let receivedStatus = 0;
    http.get('/api/patients').subscribe({ error: (error) => (receivedStatus = error.status) });

    controller.expectOne('/api/patients').flush({}, { status: 401, statusText: 'Unauthorized' });

    expect(logout).toHaveBeenCalledWith(false);
    expect(navigate).toHaveBeenCalledWith(['/login'], { queryParams: { reason: 'session-expired' } });
    expect(receivedStatus).toBe(401); // the error is still passed on to the caller
  });

  it('a 401 from the login endpoint itself does not trigger a redirect', () => {
    http.post('/api/auth/login', {}).subscribe({ error: () => undefined });
    controller.expectOne('/api/auth/login').flush({}, { status: 401, statusText: 'Unauthorized' });
    expect(logout).not.toHaveBeenCalled();
  });
});
