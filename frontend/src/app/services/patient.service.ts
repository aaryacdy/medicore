import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE_URL } from '../core/config/api.config';
import { Appointment } from '../models/appointment.model';
import { Page, PageQuery } from '../models/page.model';
import { Patient, PatientRequest, PatientSearch } from '../models/patient.model';
import { toHttpParams } from '../shared/utils/http.utils';

/**
 * Talks to /api/patients. Each method returns a "cold" Observable: nothing is sent
 * until a component subscribes (similar to a lazily-executed Java CompletableFuture supplier).
 */
@Injectable({ providedIn: 'root' })
export class PatientService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${API_BASE_URL}/patients`;

  search(search: PatientSearch, query: PageQuery = {}): Observable<Page<Patient>> {
    return this.http.get<Page<Patient>>(this.baseUrl, { params: toHttpParams({ ...search, ...query }) });
  }

  getById(id: number): Observable<Patient> {
    return this.http.get<Patient>(`${this.baseUrl}/${id}`);
  }

  getMine(): Observable<Patient> {
    return this.http.get<Patient>(`${this.baseUrl}/me`);
  }

  history(id: number, query: PageQuery = {}): Observable<Page<Appointment>> {
    return this.http.get<Page<Appointment>>(`${this.baseUrl}/${id}/appointments`, { params: toHttpParams(query) });
  }

  create(request: PatientRequest): Observable<Patient> {
    return this.http.post<Patient>(this.baseUrl, request);
  }

  update(id: number, request: PatientRequest): Observable<Patient> {
    return this.http.put<Patient>(`${this.baseUrl}/${id}`, request);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }
}
