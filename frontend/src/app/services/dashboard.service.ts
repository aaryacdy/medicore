import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE_URL } from '../core/config/api.config';
import { DashboardStatistics } from '../models/dashboard.model';

@Injectable({ providedIn: 'root' })
export class DashboardService {
  private readonly http = inject(HttpClient);

  statistics(): Observable<DashboardStatistics> {
    return this.http.get<DashboardStatistics>(`${API_BASE_URL}/dashboard/statistics`);
  }
}
