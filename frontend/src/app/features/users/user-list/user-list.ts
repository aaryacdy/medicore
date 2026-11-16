import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSlideToggleChange, MatSlideToggleModule } from '@angular/material/slide-toggle';
import { MatTableModule } from '@angular/material/table';
import { MatTabsModule } from '@angular/material/tabs';
import { filter } from 'rxjs';
import { NotificationService } from '../../../core/services/notification.service';
import { AuditLog, UserAccount } from '../../../models/user.model';
import { AuthService } from '../../../services/auth.service';
import { UserService } from '../../../services/user.service';
import { PageHeader } from '../../../shared/components/page-header/page-header';
import { UserFormDialog } from '../user-form-dialog/user-form-dialog';

/** ADMIN: list accounts, create staff, activate/deactivate, and view the audit log. */
@Component({
  selector: 'app-user-list',
  imports: [
    DatePipe, MatTableModule, MatPaginatorModule, MatButtonModule, MatIconModule, MatSlideToggleModule,
    MatProgressBarModule, MatTabsModule, PageHeader,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './user-list.html',
})
export class UserList {
  private readonly userService = inject(UserService);
  private readonly notifications = inject(NotificationService);
  private readonly dialog = inject(MatDialog);
  readonly currentUserId = inject(AuthService).currentUser()?.id;

  readonly userColumns = ['name', 'roles', 'lastLogin', 'active'];
  readonly auditColumns = ['when', 'actor', 'action', 'entity'];

  readonly users = signal<UserAccount[]>([]);
  readonly usersTotal = signal(0);
  readonly usersPage = signal(0);
  readonly auditLogs = signal<AuditLog[]>([]);
  readonly auditTotal = signal(0);
  readonly auditPage = signal(0);
  readonly loading = signal(false);

  constructor() {
    this.loadUsers();
    this.loadAudit();
  }

  loadUsers(): void {
    this.loading.set(true);
    this.userService.list({ page: this.usersPage(), size: 10 }).subscribe({
      next: (page) => {
        this.users.set(page.content);
        this.usersTotal.set(page.totalElements);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.loading.set(false);
        this.notifications.error(error);
      },
    });
  }

  loadAudit(): void {
    this.userService.auditLogs({ page: this.auditPage(), size: 10 }).subscribe({
      next: (page) => {
        this.auditLogs.set(page.content);
        this.auditTotal.set(page.totalElements);
      },
      error: (error: unknown) => this.notifications.error(error),
    });
  }

  onUsersPage(event: PageEvent): void {
    this.usersPage.set(event.pageIndex);
    this.loadUsers();
  }

  onAuditPage(event: PageEvent): void {
    this.auditPage.set(event.pageIndex);
    this.loadAudit();
  }

  openCreate(): void {
    this.dialog
      .open(UserFormDialog, { width: '480px' })
      .afterClosed()
      .pipe(filter((user): user is UserAccount => !!user))
      .subscribe((user) => {
        this.notifications.success(`Account created for ${user.fullName}`);
        this.loadUsers();
        this.loadAudit();
      });
  }

  toggleActive(user: UserAccount, change: MatSlideToggleChange): void {
    this.userService.setActive(user.id, change.checked).subscribe({
      next: (updated) => {
        this.users.update((list) => list.map((u) => (u.id === updated.id ? updated : u)));
        this.notifications.success(`${updated.fullName} ${updated.active ? 'activated' : 'deactivated'}`);
        this.loadAudit();
      },
      error: (error: unknown) => {
        change.source.checked = !change.checked; // revert the toggle
        this.notifications.error(error);
      },
    });
  }

  roleLabel(user: UserAccount): string {
    return user.roles.map((role) => role.charAt(0) + role.slice(1).toLowerCase()).join(', ');
  }
}
