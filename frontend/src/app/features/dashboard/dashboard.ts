import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTableModule } from '@angular/material/table';
import { RouterLink } from '@angular/router';
import { DashboardStatistics } from '../../models/dashboard.model';
import { AuthService } from '../../services/auth.service';
import { DashboardService } from '../../services/dashboard.service';
import { BarChart, BarDatum } from '../../shared/components/bar-chart/bar-chart';
import { EmptyState } from '../../shared/components/empty-state/empty-state';
import { PageHeader } from '../../shared/components/page-header/page-header';
import { StatCard } from '../../shared/components/stat-card/stat-card';
import { StatusChip } from '../../shared/components/status-chip/status-chip';
import { HasRoleDirective } from '../../shared/directives/has-role.directive';
import { ShortTimePipe } from '../../shared/pipes/short-time.pipe';
import { fromIsoDate } from '../../shared/utils/date.utils';
import { errorMessage } from '../../shared/utils/error.utils';

/**
 * Dashboard – every number comes from GET /api/dashboard/statistics.
 *
 * Pattern used on every page:
 *   loading = signal(true) → call service → set data signal → loading.set(false)
 * Templates read signals like functions: stats()?.totalPatients
 */
@Component({
  selector: 'app-dashboard',
  imports: [
    DatePipe, RouterLink, MatIconModule, MatButtonModule, MatProgressBarModule, MatTableModule, PageHeader,
    StatCard, StatusChip, BarChart, EmptyState, ShortTimePipe, HasRoleDirective,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './dashboard.html',
  styleUrl: './dashboard.css',
})
export class Dashboard {
  private readonly dashboardService = inject(DashboardService);
  private readonly authService = inject(AuthService);

  readonly loading = signal(true);
  readonly errorText = signal<string | null>(null);
  readonly stats = signal<DashboardStatistics | null>(null);

  readonly greeting = computed(() => {
    const hour = new Date().getHours();
    const part = hour < 12 ? 'Good morning' : hour < 18 ? 'Good afternoon' : 'Good evening';
    return `${part}, ${this.authService.currentUser()?.fullName ?? ''}`;
  });

  /** Derived chart data: recalculated only when stats() changes. */
  readonly chartData = computed<BarDatum[]>(() =>
    (this.stats()?.appointmentsLast7Days ?? []).map((day) => ({
      label: fromIsoDate(day.date).toLocaleDateString('en-GB', { weekday: 'short', day: 'numeric' }),
      value: day.count,
    })),
  );

  /** Percentages for the status breakdown bar. */
  readonly statusBreakdown = computed(() => {
    const s = this.stats();
    if (!s) {
      return [];
    }
    const total = Math.max(1, s.scheduledAppointments + s.completedAppointments + s.cancelledAppointments);
    return [
      { key: 'scheduled', label: 'Scheduled', value: s.scheduledAppointments, percent: (s.scheduledAppointments / total) * 100 },
      { key: 'completed', label: 'Completed', value: s.completedAppointments, percent: (s.completedAppointments / total) * 100 },
      { key: 'cancelled', label: 'Cancelled', value: s.cancelledAppointments, percent: (s.cancelledAppointments / total) * 100 },
    ];
  });

  readonly recentColumns = ['patient', 'doctor', 'when', 'status'];

  constructor() {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.errorText.set(null);
    this.dashboardService.statistics().subscribe({
      next: (stats) => {
        this.stats.set(stats);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.errorText.set(errorMessage(error, 'Could not load dashboard statistics'));
        this.loading.set(false);
      },
    });
  }
}
