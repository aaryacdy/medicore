import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { Role } from '../models/auth.model';
import { AuthService } from '../services/auth.service';

/**
 * Allows the route only for the roles listed in the route's data, e.g.
 * `{ path: 'users', data: { roles: ['ADMIN'] }, canActivate: [authGuard, roleGuard] }`.
 */
export const roleGuard: CanActivateFn = (route) => {
  const authService = inject(AuthService);
  const router = inject(Router);
  const allowedRoles = (route.data['roles'] as Role[] | undefined) ?? [];

  if (allowedRoles.length === 0 || authService.hasAnyRole(...allowedRoles)) {
    return true;
  }
  return router.createUrlTree([authService.homeRoute()]);
};

/** The opposite of authGuard: logged-in users should not see the login page. */
export const guestGuard: CanActivateFn = () => {
  const authService = inject(AuthService);
  const router = inject(Router);
  return authService.isLoggedIn() ? router.createUrlTree([authService.homeRoute()]) : true;
};
