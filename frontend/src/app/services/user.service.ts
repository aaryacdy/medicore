import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE_URL } from '../core/config/api.config';
import { Page, PageQuery } from '../models/page.model';
import { AuditLog, CreateUserRequest, UserAccount } from '../models/user.model';
import { toHttpParams } from '../shared/utils/http.utils';

/** ADMIN-only endpoints: user management and audit log. */
@Injectable({ providedIn: 'root' })
export class UserService {
  private readonly http = inject(HttpClient);

  list(query: PageQuery = {}): Observable<Page<UserAccount>> {
    return this.http.get<Page<UserAccount>>(`${API_BASE_URL}/users`, { params: toHttpParams(query) });
  }

  create(request: CreateUserRequest): Observable<UserAccount> {
    return this.http.post<UserAccount>(`${API_BASE_URL}/users`, request);
  }

  setActive(id: number, active: boolean): Observable<UserAccount> {
    return this.http.patch<UserAccount>(`${API_BASE_URL}/users/${id}/status`, { active });
  }

  auditLogs(query: PageQuery = {}): Observable<Page<AuditLog>> {
    return this.http.get<Page<AuditLog>>(`${API_BASE_URL}/audit-logs`, { params: toHttpParams(query) });
  }
}
