import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatMenuModule } from '@angular/material/menu';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatTableModule } from '@angular/material/table';
import { RouterLink } from '@angular/router';
import { Observable, debounceTime, filter, switchMap } from 'rxjs';
import { NotificationService } from '../../../core/services/notification.service';
import { APPOINTMENT_STATUSES, Appointment, AppointmentStatus } from '../../../models/appointment.model';
import { Doctor } from '../../../models/doctor.model';
import { AppointmentService } from '../../../services/appointment.service';
import { AuthService } from '../../../services/auth.service';
import { DoctorService } from '../../../services/doctor.service';
import { ConfirmDialog } from '../../../shared/components/confirm-dialog/confirm-dialog';
import { EmptyState } from '../../../shared/components/empty-state/empty-state';
import { PageHeader } from '../../../shared/components/page-header/page-header';
import { StatusChip } from '../../../shared/components/status-chip/status-chip';
import { HasRoleDirective } from '../../../shared/directives/has-role.directive';
import { ShortTimePipe } from '../../../shared/pipes/short-time.pipe';
import { toIsoDate } from '../../../shared/utils/date.utils';
import { CancelDialog } from '../cancel-dialog/cancel-dialog';

/**
 * Appointment list. The SAME page serves every role: the backend automatically returns
 * only a doctor's or patient's own appointments, so the frontend needs no special logic.
 */
@Component({
  selector: 'app-appointment-list',
  imports: [
    DatePipe, ReactiveFormsModule, RouterLink, MatTableModule, MatPaginatorModule, MatFormFieldModule, MatInputModule,
    MatSelectModule, MatDatepickerModule, MatIconModule, MatButtonModule, MatMenuModule, MatProgressBarModule,
    PageHeader, StatusChip, EmptyState, ShortTimePipe, HasRoleDirective,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './appointment-list.html',
})
export class AppointmentList {
  private readonly appointmentService = inject(AppointmentService);
  private readonly doctorService = inject(DoctorService);
  private readonly authService = inject(AuthService);
  private readonly notifications = inject(NotificationService);
  private readonly dialog = inject(MatDialog);

  readonly statuses = APPOINTMENT_STATUSES;
  readonly isFrontDesk = computed(() => this.authService.hasAnyRole('ADMIN', 'RECEPTIONIST'));
  readonly isPatient = computed(() => this.authService.roles().length === 1 && this.authService.hasAnyRole('PATIENT'));
  readonly columns = computed(() =>
    this.isPatient()
      ? ['when', 'doctor', 'reason', 'status', 'actions']
      : ['when', 'patient', 'doctor', 'reason', 'status', 'actions'],
  );

  readonly filters = inject(FormBuilder).group({
    from: [null as Date | null],
    to: [null as Date | null],
    status: ['' as AppointmentStatus | ''],
    doctorId: [null as number | null],
  });

  readonly doctors = signal<Doctor[]>([]);
  readonly appointments = signal<Appointment[]>([]);
  readonly total = signal(0);
  readonly pageIndex = signal(0);
  readonly pageSize = signal(10);
  readonly loading = signal(false);

  constructor() {
    if (this.isFrontDesk()) {
      this.doctorService.search({}, { size: 100, sort: 'lastName,asc' }).subscribe((page) => this.doctors.set(page.content));
    }
    this.filters.valueChanges.pipe(debounceTime(150), takeUntilDestroyed()).subscribe(() => {
      this.pageIndex.set(0);
      this.reload();
    });
    this.reload();
  }

  isPast(appointment: Appointment): boolean {
    return new Date(`${appointment.appointmentDate}T${appointment.startTime}`).getTime() <= Date.now();
  }

  showToday(): void {
    const today = new Date();
    this.filters.patchValue({ from: today, to: today });
  }

  clearFilters(): void {
    this.filters.reset({ from: null, to: null, status: '', doctorId: null });
  }

  onPage(event: PageEvent): void {
    this.pageIndex.set(event.pageIndex);
    this.pageSize.set(event.pageSize);
    this.reload();
  }

  reload(): void {
    const f = this.filters.getRawValue();
    this.loading.set(true);
    this.appointmentService
      .search(
        {
          from: f.from ? toIsoDate(f.from) : undefined,
          to: f.to ? toIsoDate(f.to) : undefined,
          status: f.status ?? '',
          doctorId: f.doctorId,
        },
        { page: this.pageIndex(), size: this.pageSize(), sort: 'appointmentDate,desc' },
      )
      .subscribe({
        next: (page) => {
          this.appointments.set(page.content);
          this.total.set(page.totalElements);
          this.loading.set(false);
        },
        error: (error: unknown) => {
          this.loading.set(false);
          this.notifications.error(error);
        },
      });
  }

  complete(appointment: Appointment): void {
    this.runAndRefresh(
      this.appointmentService.updateStatus(appointment.id, { status: 'COMPLETED' }),
      'Marked as completed',
    );
  }

  cancel(appointment: Appointment): void {
    this.dialog
      .open(CancelDialog, { data: appointment, width: '460px' })
      .afterClosed()
      .pipe(
        filter((reason): reason is string => reason !== undefined),
        switchMap((reason) =>
          this.appointmentService.updateStatus(appointment.id, { status: 'CANCELLED', cancellationReason: reason || null }),
        ),
      )
      .subscribe({
        next: () => {
          this.notifications.success('Appointment cancelled');
          this.reload();
        },
        error: (error: unknown) => this.notifications.error(error),
      });
  }

  remove(appointment: Appointment): void {
    this.dialog
      .open(ConfirmDialog, {
        width: '420px',
        data: {
          title: 'Delete permanently?',
          message: 'This cancelled appointment will be removed completely. This cannot be undone.',
          confirmText: 'Delete',
          danger: true,
        },
      })
      .afterClosed()
      .pipe(
        filter((confirmed) => confirmed === true),
        switchMap(() => this.appointmentService.delete(appointment.id)),
      )
      .subscribe({
        next: () => {
          this.notifications.success('Appointment deleted');
          this.reload();
        },
        error: (error: unknown) => this.notifications.error(error),
      });
  }

  private runAndRefresh(call: Observable<unknown>, successMessage: string): void {
    call.subscribe({
      next: () => {
        this.notifications.success(successMessage);
        this.reload();
      },
      error: (error: unknown) => this.notifications.error(error),
    });
  }
}
