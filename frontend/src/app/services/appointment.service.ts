import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE_URL } from '../core/config/api.config';
import {
  Appointment,
  AppointmentRequest,
  AppointmentSearch,
  StatusUpdateRequest,
} from '../models/appointment.model';
import { Page, PageQuery } from '../models/page.model';
import { toHttpParams } from '../shared/utils/http.utils';

@Injectable({ providedIn: 'root' })
export class AppointmentService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${API_BASE_URL}/appointments`;

  search(search: AppointmentSearch, query: PageQuery = {}): Observable<Page<Appointment>> {
    return this.http.get<Page<Appointment>>(this.baseUrl, { params: toHttpParams({ ...search, ...query }) });
  }

  getById(id: number): Observable<Appointment> {
    return this.http.get<Appointment>(`${this.baseUrl}/${id}`);
  }

  create(request: AppointmentRequest): Observable<Appointment> {
    return this.http.post<Appointment>(this.baseUrl, request);
  }

  update(id: number, request: AppointmentRequest): Observable<Appointment> {
    return this.http.put<Appointment>(`${this.baseUrl}/${id}`, request);
  }

  updateStatus(id: number, request: StatusUpdateRequest): Observable<Appointment> {
    return this.http.patch<Appointment>(`${this.baseUrl}/${id}/status`, request);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }
}
