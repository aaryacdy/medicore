import { ChangeDetectionStrategy, Component, input } from '@angular/core';

/**
 * Page title bar. Shows CONTENT PROJECTION: whatever the parent puts between
 * <app-page-header> ... </app-page-header> is rendered where <ng-content /> is
 * (used for action buttons on the right).
 */
@Component({
  selector: 'app-page-header',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <header class="page-header">
      <div>
        <h1>{{ title() }}</h1>
        @if (subtitle()) {
          <p class="subtitle">{{ subtitle() }}</p>
        }
      </div>
      <div class="actions"><ng-content /></div>
    </header>
  `,
  styles: `
    .page-header { display: flex; justify-content: space-between; align-items: flex-end; gap: 16px;
      flex-wrap: wrap; margin-bottom: 20px; }
    h1 { margin: 0; font-size: 1.6rem; font-weight: 650; letter-spacing: -0.01em; color: var(--mc-text); }
    .subtitle { margin: 4px 0 0; color: var(--mc-text-muted); }
    .actions { display: flex; gap: 8px; flex-wrap: wrap; }
  `,
})
export class PageHeader {
  /** Signal-based input (Angular 17.1+). Read it like a function: title() */
  readonly title = input.required<string>();
  readonly subtitle = input<string>('');
}
