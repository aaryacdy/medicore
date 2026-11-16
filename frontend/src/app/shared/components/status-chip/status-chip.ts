import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { AppointmentStatus } from '../../../models/appointment.model';

/** Coloured pill for an appointment status. Colour is never the only signal: the text is shown too. */
@Component({
  selector: 'app-status-chip',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<span class="chip" [class]="cssClass()">{{ label() }}</span>`,
  styles: `
    .chip { display: inline-block; padding: 2px 10px; border-radius: 999px; font-size: 0.78rem;
      font-weight: 600; letter-spacing: 0.02em; white-space: nowrap; }
    .scheduled { background: #e3f0ff; color: #0b4f9c; }
    .completed { background: #e3f6ea; color: #17663a; }
    .cancelled { background: #fde8e8; color: #9b1c1c; }
  `,
})
export class StatusChip {
  readonly status = input.required<AppointmentStatus>();

  /** computed(): re-calculated only when status() changes. */
  readonly cssClass = computed(() => `chip ${this.status().toLowerCase()}`);
  readonly label = computed(() => this.status().charAt(0) + this.status().slice(1).toLowerCase());
}
