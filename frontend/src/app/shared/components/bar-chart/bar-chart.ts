import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

export interface BarDatum {
  label: string;
  value: number;
}

/**
 * A tiny, dependency-free bar chart built from HTML + CSS.
 * For a seven-bar chart a charting library (≈100 kB+) would be overkill.
 * Each bar has an accessible label, and the exact value is printed above it.
 */
@Component({
  selector: 'app-bar-chart',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="chart" role="img" [attr.aria-label]="ariaLabel()">
      @for (bar of bars(); track bar.label) {
        <div class="column">
          <span class="value">{{ bar.value }}</span>
          <div class="track"><div class="bar" [style.height.%]="bar.percent"></div></div>
          <span class="label">{{ bar.label }}</span>
        </div>
      }
    </div>
  `,
  styles: `
    .chart { display: flex; align-items: flex-end; gap: 12px; height: 200px; padding-top: 8px; }
    .column { flex: 1; display: flex; flex-direction: column; align-items: center; height: 100%; min-width: 0; }
    .track { flex: 1; width: 100%; max-width: 44px; display: flex; align-items: flex-end; }
    .bar { width: 100%; min-height: 3px; border-radius: 8px 8px 3px 3px; background: var(--mc-primary); }
    .value { font-size: 0.8rem; font-weight: 600; color: var(--mc-text); margin-bottom: 4px; }
    .label { font-size: 0.75rem; color: var(--mc-text-muted); margin-top: 6px; white-space: nowrap; }
  `,
})
export class BarChart {
  readonly data = input.required<BarDatum[]>();
  readonly title = input('Chart');

  readonly bars = computed(() => {
    const max = Math.max(1, ...this.data().map((datum) => datum.value));
    return this.data().map((datum) => ({ ...datum, percent: (datum.value / max) * 100 }));
  });

  readonly ariaLabel = computed(
    () => `${this.title()}: ` + this.data().map((datum) => `${datum.label} ${datum.value}`).join(', '),
  );
}
