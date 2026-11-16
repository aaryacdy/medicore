import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE_URL } from '../core/config/api.config';
import { AvailabilityRequest, Doctor, DoctorRequest, DoctorSearch, TimeSlot } from '../models/doctor.model';
import { Page, PageQuery } from '../models/page.model';
import { toHttpParams } from '../shared/utils/http.utils';

@Injectable({ providedIn: 'root' })
export class DoctorService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${API_BASE_URL}/doctors`;

  search(search: DoctorSearch, query: PageQuery = {}): Observable<Page<Doctor>> {
    return this.http.get<Page<Doctor>>(this.baseUrl, { params: toHttpParams({ ...search, ...query }) });
  }

  getById(id: number): Observable<Doctor> {
    return this.http.get<Doctor>(`${this.baseUrl}/${id}`);
  }

  specialisations(): Observable<string[]> {
    return this.http.get<string[]>(`${this.baseUrl}/specialisations`);
  }

  availableSlots(doctorId: number, date: string): Observable<TimeSlot[]> {
    return this.http.get<TimeSlot[]>(`${this.baseUrl}/${doctorId}/available-slots`, { params: { date } });
  }

  create(request: DoctorRequest): Observable<Doctor> {
    return this.http.post<Doctor>(this.baseUrl, request);
  }

  update(id: number, request: DoctorRequest): Observable<Doctor> {
    return this.http.put<Doctor>(`${this.baseUrl}/${id}`, request);
  }

  updateAvailability(id: number, request: AvailabilityRequest): Observable<Doctor> {
    return this.http.patch<Doctor>(`${this.baseUrl}/${id}/availability`, request);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }
}
