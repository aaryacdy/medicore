import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { API_BASE_URL } from '../core/config/api.config';
import { AuthService } from '../services/auth.service';

/**
 * A functional HTTP interceptor – it sits between every HttpClient call and the network
 * (similar to a Spring HandlerInterceptor / servlet Filter, but in the browser).
 *
 * 1. Adds "Authorization: Bearer <token>" to calls to OUR API (never to third-party URLs).
 * 2. If the API answers 401 (token expired or invalid), clears the session and goes to /login.
 */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const authService = inject(AuthService);
  const router = inject(Router);

  const token = authService.getToken();
  const isApiCall = request.url.startsWith(API_BASE_URL);
  const isLoginCall = request.url.startsWith(`${API_BASE_URL}/auth/login`);

  // HttpRequest is immutable: clone() returns a modified copy.
  const authorisedRequest =
    token && isApiCall ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : request;

  return next(authorisedRequest).pipe(
    catchError((error: unknown) => {
      if (error instanceof HttpErrorResponse && error.status === 401 && isApiCall && !isLoginCall) {
        authService.logout(false);
        router.navigate(['/login'], { queryParams: { reason: 'session-expired' } });
      }
      return throwError(() => error); // let the component show its own message too
    }),
  );
};
