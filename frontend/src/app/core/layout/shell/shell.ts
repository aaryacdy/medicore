import { BreakpointObserver } from '@angular/cdk/layout';
import { ChangeDetectionStrategy, Component, computed, inject, viewChild } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatDividerModule } from '@angular/material/divider';
import { MatIconModule } from '@angular/material/icon';
import { MatListModule } from '@angular/material/list';
import { MatMenuModule } from '@angular/material/menu';
import { MatSidenav, MatSidenavModule } from '@angular/material/sidenav';
import { MatToolbarModule } from '@angular/material/toolbar';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { map } from 'rxjs';
import { Role } from '../../../models/auth.model';
import { AuthService } from '../../../services/auth.service';

interface NavItem {
  label: string;
  icon: string;
  route: string;
  roles: Role[];
}

const NAV_ITEMS: NavItem[] = [
  { label: 'Dashboard', icon: 'space_dashboard', route: '/dashboard', roles: ['ADMIN', 'RECEPTIONIST', 'DOCTOR'] },
  { label: 'Patients', icon: 'groups', route: '/patients', roles: ['ADMIN', 'RECEPTIONIST', 'DOCTOR'] },
  { label: 'Doctors', icon: 'stethoscope', route: '/doctors', roles: ['ADMIN', 'RECEPTIONIST', 'DOCTOR', 'PATIENT'] },
  { label: 'Appointments', icon: 'event_note', route: '/appointments', roles: ['ADMIN', 'RECEPTIONIST', 'DOCTOR', 'PATIENT'] },
  { label: 'Users', icon: 'manage_accounts', route: '/users', roles: ['ADMIN'] },
  { label: 'My profile', icon: 'account_circle', route: '/profile', roles: ['ADMIN', 'RECEPTIONIST', 'DOCTOR', 'PATIENT'] },
];

/**
 * The application frame: sidebar + top bar + <router-outlet> where pages appear.
 * Uses RxJS for an EVENT STREAM (screen size changes) and converts it to a signal with toSignal().
 */
@Component({
  selector: 'app-shell',
  imports: [
    RouterOutlet, RouterLink, RouterLinkActive, MatSidenavModule, MatToolbarModule, MatListModule,
    MatIconModule, MatButtonModule, MatMenuModule, MatDividerModule, MatTooltipModule,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './shell.html',
  styleUrl: './shell.css',
})
export class Shell {
  private readonly authService = inject(AuthService);
  private readonly sidenav = viewChild.required(MatSidenav);

  readonly user = this.authService.currentUser;

  /** true on phones/tablets (< 960px): the sidebar becomes an overlay drawer. */
  readonly isHandset = toSignal(
    inject(BreakpointObserver).observe('(max-width: 959.98px)').pipe(map((state) => state.matches)),
    { initialValue: false },
  );

  readonly navItems = computed(() => NAV_ITEMS.filter((item) => this.authService.hasAnyRole(...item.roles)));

  readonly initials = computed(() =>
    (this.user()?.fullName ?? '?')
      .replace(/^Dr\s+/i, '')
      .split(' ')
      .map((part) => part.charAt(0))
      .slice(0, 2)
      .join('')
      .toUpperCase(),
  );

  readonly roleLabel = computed(() =>
    (this.user()?.roles ?? []).map((role) => role.charAt(0) + role.slice(1).toLowerCase()).join(', '),
  );

  closeIfHandset(): void {
    if (this.isHandset()) {
      this.sidenav().close();
    }
  }

  logout(): void {
    this.authService.logout();
  }
}
