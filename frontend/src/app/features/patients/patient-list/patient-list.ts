import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatTableModule } from '@angular/material/table';
import { Router, RouterLink } from '@angular/router';
import { debounceTime, distinctUntilChanged } from 'rxjs';
import { NotificationService } from '../../../core/services/notification.service';
import { GENDER_LABELS, Gender } from '../../../models/auth.model';
import { Patient } from '../../../models/patient.model';
import { PatientService } from '../../../services/patient.service';
import { EmptyState } from '../../../shared/components/empty-state/empty-state';
import { PageHeader } from '../../../shared/components/page-header/page-header';
import { HasRoleDirective } from '../../../shared/directives/has-role.directive';

/**
 * Patient list with search, filter and SERVER-SIDE pagination.
 *
 * RxJS shines for the search box: valueChanges is a STREAM of keystrokes.
 *   debounceTime(300)      → wait until the user pauses typing
 *   distinctUntilChanged() → ignore if the text did not actually change
 *   takeUntilDestroyed()   → unsubscribe automatically when the page is closed (no memory leak)
 */
@Component({
  selector: 'app-patient-list',
  imports: [
    DatePipe, ReactiveFormsModule, RouterLink, MatTableModule, MatPaginatorModule, MatFormFieldModule, MatInputModule,
    MatSelectModule, MatIconModule, MatButtonModule, MatProgressBarModule, PageHeader, EmptyState, HasRoleDirective,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './patient-list.html',
})
export class PatientList {
  private readonly patientService = inject(PatientService);
  private readonly notifications = inject(NotificationService);
  private readonly router = inject(Router);

  readonly genders = Object.entries(GENDER_LABELS) as [Gender, string][];
  readonly genderLabels = GENDER_LABELS;
  readonly columns = ['name', 'dateOfBirth', 'gender', 'phone', 'email', 'actions'];

  readonly searchControl = new FormControl('', { nonNullable: true });
  readonly genderControl = new FormControl<Gender | ''>('', { nonNullable: true });

  readonly patients = signal<Patient[]>([]);
  readonly total = signal(0);
  readonly pageIndex = signal(0);
  readonly pageSize = signal(10);
  readonly loading = signal(false);

  constructor() {
    this.searchControl.valueChanges
      .pipe(debounceTime(300), distinctUntilChanged(), takeUntilDestroyed())
      .subscribe(() => this.reload(true));
    this.genderControl.valueChanges.pipe(takeUntilDestroyed()).subscribe(() => this.reload(true));
    this.reload();
  }

  onPage(event: PageEvent): void {
    this.pageIndex.set(event.pageIndex);
    this.pageSize.set(event.pageSize);
    this.reload();
  }

  /** Table rows from *matCellDef are untyped, so look the label up through a typed method. */
  genderLabel(gender: Gender): string {
    return this.genderLabels[gender] ?? gender;
  }

  open(patient: Patient): void {
    this.router.navigate(['/patients', patient.id]);
  }

  /** @param resetPage go back to page 1 when the search criteria change */
  reload(resetPage = false): void {
    if (resetPage) {
      this.pageIndex.set(0);
    }
    this.loading.set(true);
    this.patientService
      .search(
        { q: this.searchControl.value.trim(), gender: this.genderControl.value },
        { page: this.pageIndex(), size: this.pageSize(), sort: 'lastName,asc' },
      )
      .subscribe({
        next: (page) => {
          this.patients.set(page.content);
          this.total.set(page.totalElements);
          this.loading.set(false);
        },
        error: (error: unknown) => {
          this.loading.set(false);
          this.notifications.error(error);
        },
      });
  }
}
