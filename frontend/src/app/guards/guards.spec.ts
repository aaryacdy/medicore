import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot, UrlTree, provideRouter } from '@angular/router';
import { Role } from '../models/auth.model';
import { AuthService } from '../services/auth.service';
import { authGuard } from './auth.guard';
import { guestGuard, roleGuard } from './role.guard';

/**
 * Functional guards are plain functions, so we call them inside
 * TestBed.runInInjectionContext (they use inject()).
 */
describe('route guards', () => {
  let loggedIn = false;
  let roles: Role[] = [];

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        {
          provide: AuthService,
          useValue: {
            isLoggedIn: () => loggedIn,
            hasAnyRole: (...allowed: Role[]) => roles.some((role) => allowed.includes(role)),
            homeRoute: () => (roles.includes('PATIENT') ? '/appointments' : '/dashboard'),
          },
        },
      ],
    });
  });

  const runGuard = (guard: typeof authGuard, data: Record<string, unknown> = {}, url = '/patients') =>
    TestBed.runInInjectionContext(() =>
      guard({ data } as unknown as ActivatedRouteSnapshot, { url } as RouterStateSnapshot),
    );
  const serialize = (result: unknown) => TestBed.inject(Router).serializeUrl(result as UrlTree);

  describe('authGuard', () => {
    it('redirects anonymous users to /login and remembers where they were going', () => {
      loggedIn = false;
      const result = runGuard(authGuard, {}, '/patients/3');
      expect(result).toBeInstanceOf(UrlTree);
      expect(serialize(result)).toBe('/login?returnUrl=%2Fpatients%2F3');
    });

    it('lets logged-in users through', () => {
      loggedIn = true;
      expect(runGuard(authGuard)).toBe(true);
    });
  });

  describe('roleGuard', () => {
    it('allows a user whose role is listed', () => {
      roles = ['RECEPTIONIST'];
      expect(runGuard(roleGuard, { roles: ['ADMIN', 'RECEPTIONIST'] })).toBe(true);
    });

    it('sends a PATIENT away from an ADMIN page to their home route', () => {
      roles = ['PATIENT'];
      const result = runGuard(roleGuard, { roles: ['ADMIN'] });
      expect(serialize(result)).toBe('/appointments');
    });

    it('allows any logged-in user when the route lists no roles', () => {
      roles = ['DOCTOR'];
      expect(runGuard(roleGuard, {})).toBe(true);
    });
  });

  describe('guestGuard', () => {
    it('keeps logged-in users away from the login page', () => {
      loggedIn = true;
      roles = ['ADMIN'];
      expect(serialize(runGuard(guestGuard))).toBe('/dashboard');
    });
  });
});
