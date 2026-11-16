import { HttpErrorResponse } from '@angular/common/http';
import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { Role } from '../../models/auth.model';
import { AuthService } from '../../services/auth.service';
import { DashboardService } from '../../services/dashboard.service';
import { dashboardStats, user } from '../../testing/test-data';
import { Dashboard } from './dashboard';

describe('Dashboard', () => {
  const dashboardService = { statistics: vi.fn() };
  const authService = {
    currentUser: signal(user(['RECEPTIONIST'], { fullName: 'Riya Shah' })),
    hasAnyRole: (...roles: Role[]) => roles.includes('RECEPTIONIST'),
  };

  async function render(): Promise<ComponentFixture<Dashboard>> {
    await TestBed.configureTestingModule({
      imports: [Dashboard],
      providers: [
        provideRouter([]),
        { provide: DashboardService, useValue: dashboardService },
        { provide: AuthService, useValue: authService },
      ],
    }).compileComponents();
    const fixture = TestBed.createComponent(Dashboard);
    await fixture.whenStable();
    return fixture;
  }

  beforeEach(() => dashboardService.statistics.mockReset());

  it('renders the statistics returned by the API (nothing hard-coded)', async () => {
    dashboardService.statistics.mockReturnValue(of(dashboardStats()));
    const fixture = await render();
    const values = Array.from(fixture.nativeElement.querySelectorAll('[data-testid="stat-value"]'))
      .map((el) => (el as HTMLElement).textContent?.trim());

    expect(values).toEqual(['12', '5', '4', '17', '6', '2']);
    expect(fixture.nativeElement.textContent).toContain('Olivia Bennett'); // recent appointments table
  });

  it('builds seven chart bars from appointmentsLast7Days', async () => {
    dashboardService.statistics.mockReturnValue(of(dashboardStats()));
    const fixture = await render();
    expect(fixture.componentInstance.chartData().length).toBe(7);
    expect(fixture.nativeElement.querySelectorAll('app-bar-chart .bar').length).toBe(7);
  });

  it('shows an error with a retry button when loading fails', async () => {
    dashboardService.statistics.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 500, error: { message: 'An unexpected error occurred' } })),
    );
    const fixture = await render();
    expect(fixture.nativeElement.querySelector('[role="alert"]')?.textContent).toContain('An unexpected error occurred');
  });

  it('greets the logged-in user by name', async () => {
    dashboardService.statistics.mockReturnValue(of(dashboardStats()));
    const fixture = await render();
    expect(fixture.nativeElement.querySelector('h1')?.textContent).toContain('Riya Shah');
  });
});
