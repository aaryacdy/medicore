import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';

export type StatTone = 'blue' | 'teal' | 'violet' | 'green' | 'amber' | 'red';

@Component({
  selector: 'app-stat-card',
  imports: [MatIconModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="card">
      <div class="icon" [class]="'icon ' + tone()"><mat-icon aria-hidden="true">{{ icon() }}</mat-icon></div>
      <div>
        <div class="label">{{ label() }}</div>
        <div class="value" data-testid="stat-value">{{ value() }}</div>
      </div>
    </div>
  `,
  styles: `
    .card { display: flex; align-items: center; gap: 14px; padding: 18px; border-radius: 14px;
      background: var(--mc-surface); border: 1px solid var(--mc-border); height: 100%; box-sizing: border-box; }
    .icon { width: 46px; height: 46px; border-radius: 12px; display: grid; place-items: center; flex-shrink: 0; }
    .label { color: var(--mc-text-muted); font-size: 0.85rem; }
    .value { font-size: 1.7rem; font-weight: 700; color: var(--mc-text); line-height: 1.2; }
    .blue { background: #e6f0ff; color: #1d5fd1; }
    .teal { background: #e0f5f3; color: #0f766e; }
    .violet { background: #efe9fe; color: #6d28d9; }
    .green { background: #e3f6ea; color: #17663a; }
    .amber { background: #fff4dc; color: #a15c07; }
    .red { background: #fde8e8; color: #b42318; }
    @media (max-width: 599.98px) {
      .card { flex-direction: column; align-items: flex-start; gap: 8px; padding: 14px; }
      .icon { width: 36px; height: 36px; }
      .value { font-size: 1.4rem; }
    }
  `,
})
export class StatCard {
  readonly label = input.required<string>();
  readonly value = input.required<number | string>();
  readonly icon = input('insights');
  readonly tone = input<StatTone>('blue');
}
