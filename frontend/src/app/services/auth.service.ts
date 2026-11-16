import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, map, tap } from 'rxjs';
import { API_BASE_URL } from '../core/config/api.config';
import { CurrentUser, LoginRequest, LoginResponse, RegisterRequest, Role } from '../models/auth.model';

const STORAGE_KEY = 'medicore.session';

interface StoredSession {
  token: string;
  expiresAt: string;
  user: CurrentUser;
}

/**
 * Holds the logged-in user's session.
 *
 * SIGNALS vs RXJS in this class:
 *  - The session is STATE ("who is logged in right now?") → a signal. Any component that
 *    reads `currentUser()` re-renders automatically when it changes.
 *  - Login is an EVENT that happens once and may fail → an Observable from HttpClient.
 *
 * `providedIn: 'root'` = one shared instance for the whole app (like a Spring singleton bean).
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  /** Private writable signal; components only get read-only views of it. */
  private readonly session = signal<StoredSession | null>(readStoredSession());

  /** computed() derives new signals that update automatically when `session` changes. */
  readonly currentUser = computed(() => this.session()?.user ?? null);
  readonly isLoggedIn = computed(() => this.session() !== null && !isExpired(this.session()!));
  readonly roles = computed<Role[]>(() => this.currentUser()?.roles ?? []);

  login(request: LoginRequest): Observable<CurrentUser> {
    return this.http.post<LoginResponse>(`${API_BASE_URL}/auth/login`, request).pipe(
      tap((response) => this.storeSession(response)),
      map((response) => response.user),
    );
  }

  register(request: RegisterRequest): Observable<CurrentUser> {
    return this.http.post<LoginResponse>(`${API_BASE_URL}/auth/register`, request).pipe(
      tap((response) => this.storeSession(response)),
      map((response) => response.user),
    );
  }

  /** JWTs are stateless, so "logout" means forgetting the token on this device. */
  logout(redirect = true): void {
    localStorage.removeItem(STORAGE_KEY);
    this.session.set(null);
    if (redirect) {
      this.router.navigate(['/login']);
    }
  }

  /** Token for the HTTP interceptor; null when missing or expired. */
  getToken(): string | null {
    const current = this.session();
    if (!current || isExpired(current)) {
      return null;
    }
    return current.token;
  }

  hasAnyRole(...roles: Role[]): boolean {
    return this.roles().some((role) => roles.includes(role));
  }

  /** Where to send a user after login: patients have no dashboard. */
  homeRoute(): string {
    return this.hasAnyRole('ADMIN', 'RECEPTIONIST', 'DOCTOR') ? '/dashboard' : '/appointments';
  }

  private storeSession(response: LoginResponse): void {
    const stored: StoredSession = {
      token: response.accessToken,
      expiresAt: response.expiresAt,
      user: response.user,
    };
    // Trade-off: localStorage is simple and survives refresh, but is readable by any script on
    // the page (XSS risk). See ARCHITECTURE.md → "Token storage" for the cookie alternative.
    localStorage.setItem(STORAGE_KEY, JSON.stringify(stored));
    this.session.set(stored);
  }
}

function isExpired(session: StoredSession): boolean {
  return new Date(session.expiresAt).getTime() <= Date.now();
}

function readStoredSession(): StoredSession | null {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) {
      return null;
    }
    const parsed = JSON.parse(raw) as StoredSession;
    return isExpired(parsed) ? null : parsed;
  } catch {
    return null; // corrupted storage → behave as logged out
  }
}
