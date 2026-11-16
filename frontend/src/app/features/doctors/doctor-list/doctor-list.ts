import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatMenuModule } from '@angular/material/menu';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';
import { debounceTime, distinctUntilChanged, filter, merge, switchMap } from 'rxjs';
import { NotificationService } from '../../../core/services/notification.service';
import { DAYS_OF_WEEK, DayOfWeek, Doctor } from '../../../models/doctor.model';
import { AuthService } from '../../../services/auth.service';
import { DoctorService } from '../../../services/doctor.service';
import { ConfirmDialog } from '../../../shared/components/confirm-dialog/confirm-dialog';
import { EmptyState } from '../../../shared/components/empty-state/empty-state';
import { PageHeader } from '../../../shared/components/page-header/page-header';
import { HasRoleDirective } from '../../../shared/directives/has-role.directive';
import { ShortTimePipe } from '../../../shared/pipes/short-time.pipe';
import { AvailabilityDialog } from '../availability-dialog/availability-dialog';

/** Doctor directory shown as cards (search + specialisation + day filters). */
@Component({
  selector: 'app-doctor-list',
  imports: [
    ReactiveFormsModule, RouterLink, MatFormFieldModule, MatInputModule, MatSelectModule, MatIconModule,
    MatButtonModule, MatMenuModule, MatPaginatorModule, MatProgressBarModule, MatTooltipModule, PageHeader,
    EmptyState, ShortTimePipe, HasRoleDirective,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './doctor-list.html',
  styleUrl: './doctor-list.css',
})
export class DoctorList {
  private readonly doctorService = inject(DoctorService);
  private readonly authService = inject(AuthService);
  private readonly notifications = inject(NotificationService);
  private readonly dialog = inject(MatDialog);

  readonly days = DAYS_OF_WEEK;
  readonly searchControl = new FormControl('', { nonNullable: true });
  readonly specialisationControl = new FormControl('', { nonNullable: true });
  readonly dayControl = new FormControl<DayOfWeek | ''>('', { nonNullable: true });

  readonly specialisations = signal<string[]>([]);
  readonly doctors = signal<Doctor[]>([]);
  readonly total = signal(0);
  readonly pageIndex = signal(0);
  readonly loading = signal(false);
  readonly pageSize = 9;

  constructor() {
    this.doctorService.specialisations().subscribe((list) => this.specialisations.set(list));

    // merge() combines several streams into one: any filter change triggers a reload
    merge(
      this.searchControl.valueChanges.pipe(debounceTime(300), distinctUntilChanged()),
      this.specialisationControl.valueChanges,
      this.dayControl.valueChanges,
    )
      .pipe(takeUntilDestroyed())
      .subscribe(() => {
        this.pageIndex.set(0);
        this.reload();
      });
    this.reload();
  }

  /** A doctor may edit availability only on their own card; admins on every card. */
  canEditAvailability(doctor: Doctor): boolean {
    return this.authService.hasAnyRole('ADMIN') || this.authService.currentUser()?.doctorId === doctor.id;
  }

  shortDay(day: DayOfWeek): string {
    return day.charAt(0) + day.slice(1, 3).toLowerCase();
  }

  onPage(event: PageEvent): void {
    this.pageIndex.set(event.pageIndex);
    this.reload();
  }

  reload(): void {
    this.loading.set(true);
    this.doctorService
      .search(
        {
          q: this.searchControl.value.trim(),
          specialisation: this.specialisationControl.value,
          availableOn: this.dayControl.value,
        },
        { page: this.pageIndex(), size: this.pageSize, sort: 'lastName,asc' },
      )
      .subscribe({
        next: (page) => {
          this.doctors.set(page.content);
          this.total.set(page.totalElements);
          this.loading.set(false);
        },
        error: (error: unknown) => {
          this.loading.set(false);
          this.notifications.error(error);
        },
      });
  }

  editAvailability(doctor: Doctor): void {
    this.dialog
      .open(AvailabilityDialog, { data: doctor, width: '520px' })
      .afterClosed()
      .pipe(filter((updated): updated is Doctor => !!updated))
      .subscribe((updated) => {
        // Immutable update: create a new array so the signal notices the change
        this.doctors.update((list) => list.map((d) => (d.id === updated.id ? updated : d)));
        this.notifications.success('Availability updated');
      });
  }

  confirmDelete(doctor: Doctor): void {
    this.dialog
      .open(ConfirmDialog, {
        width: '440px',
        data: {
          title: 'Remove doctor?',
          message: `${doctor.fullName} will be removed from the directory. Doctors with upcoming appointments cannot be removed.`,
          confirmText: 'Remove',
          danger: true,
        },
      })
      .afterClosed()
      .pipe(
        filter((confirmed) => confirmed === true),
        switchMap(() => this.doctorService.delete(doctor.id)),
      )
      .subscribe({
        next: () => {
          this.notifications.success('Doctor removed');
          this.reload();
        },
        error: (error: unknown) => this.notifications.error(error),
      });
  }
}
