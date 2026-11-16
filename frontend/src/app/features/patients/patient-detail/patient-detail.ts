import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, input, numberAttribute, OnInit, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTableModule } from '@angular/material/table';
import { Router, RouterLink } from '@angular/router';
import { filter, switchMap } from 'rxjs';
import { NotificationService } from '../../../core/services/notification.service';
import { Appointment } from '../../../models/appointment.model';
import { GENDER_LABELS } from '../../../models/auth.model';
import { Patient } from '../../../models/patient.model';
import { PatientService } from '../../../services/patient.service';
import { ConfirmDialog, ConfirmDialogData } from '../../../shared/components/confirm-dialog/confirm-dialog';
import { EmptyState } from '../../../shared/components/empty-state/empty-state';
import { PageHeader } from '../../../shared/components/page-header/page-header';
import { StatusChip } from '../../../shared/components/status-chip/status-chip';
import { HasRoleDirective } from '../../../shared/directives/has-role.directive';
import { ShortTimePipe } from '../../../shared/pipes/short-time.pipe';

/** Patient profile + appointment history + delete (with confirmation and server-side safeguard). */
@Component({
  selector: 'app-patient-detail',
  imports: [
    DatePipe, RouterLink, MatButtonModule, MatIconModule, MatTableModule, MatPaginatorModule, MatProgressBarModule,
    PageHeader, StatusChip, EmptyState, ShortTimePipe, HasRoleDirective,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './patient-detail.html',
  styleUrl: './patient-detail.css',
})
export class PatientDetail implements OnInit {
  private readonly patientService = inject(PatientService);
  private readonly notifications = inject(NotificationService);
  private readonly dialog = inject(MatDialog);
  private readonly router = inject(Router);

  readonly id = input.required({ transform: numberAttribute });

  readonly genderLabels = GENDER_LABELS;
  readonly patient = signal<Patient | null>(null);
  readonly history = signal<Appointment[]>([]);
  readonly historyTotal = signal(0);
  readonly historyPage = signal(0);
  readonly loading = signal(true);
  readonly historyColumns = ['date', 'doctor', 'reason', 'status'];

  ngOnInit(): void {
    this.patientService.getById(this.id()).subscribe({
      next: (patient) => {
        this.patient.set(patient);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.notifications.error(error);
        this.router.navigate(['/patients']);
      },
    });
    this.loadHistory();
  }

  onHistoryPage(event: PageEvent): void {
    this.historyPage.set(event.pageIndex);
    this.loadHistory();
  }

  loadHistory(): void {
    this.patientService.history(this.id(), { page: this.historyPage(), size: 5 }).subscribe({
      next: (page) => {
        this.history.set(page.content);
        this.historyTotal.set(page.totalElements);
      },
      error: (error: unknown) => this.notifications.error(error),
    });
  }

  /**
   * RxJS chain: open dialog → keep going only if confirmed (filter) → call DELETE (switchMap).
   * switchMap "switches" from the dialog Observable to the HTTP Observable.
   */
  confirmDelete(): void {
    const patient = this.patient();
    if (!patient) {
      return;
    }
    const data: ConfirmDialogData = {
      title: 'Delete patient?',
      message: `${patient.fullName} will be removed from active records. Past appointment history is kept. `
        + 'Patients with upcoming appointments cannot be deleted.',
      confirmText: 'Delete',
      danger: true,
    };
    this.dialog
      .open(ConfirmDialog, { data, width: '440px' })
      .afterClosed()
      .pipe(
        filter((confirmed) => confirmed === true),
        switchMap(() => this.patientService.delete(patient.id)),
      )
      .subscribe({
        next: () => {
          this.notifications.success('Patient deleted');
          this.router.navigate(['/patients']);
        },
        error: (error: unknown) => this.notifications.error(error),
      });
  }
}
