import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Appointment } from '../../../models/appointment.model';

/** Asks for an optional cancellation reason. Closes with the reason string (or undefined = keep). */
@Component({
  selector: 'app-cancel-dialog',
  imports: [ReactiveFormsModule, MatDialogModule, MatButtonModule, MatFormFieldModule, MatInputModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <h2 mat-dialog-title>Cancel appointment?</h2>
    <mat-dialog-content>
      <p>{{ data.patientName }} with {{ data.doctorName }} on {{ data.appointmentDate }}.</p>
      <mat-form-field class="full-width">
        <mat-label>Reason (optional)</mat-label>
        <textarea matInput rows="3" [formControl]="reason" maxlength="500"></textarea>
      </mat-form-field>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Keep appointment</button>
      <button mat-flat-button class="danger-btn" [mat-dialog-close]="reason.value">Cancel appointment</button>
    </mat-dialog-actions>
  `,
  styles: `
    .full-width { width: 100%; }
    .danger-btn { --mat-button-filled-container-color: #b42318; }
  `,
})
export class CancelDialog {
  readonly data = inject<Appointment>(MAT_DIALOG_DATA);
  readonly reason = new FormControl('', { nonNullable: true, validators: Validators.maxLength(500) });
}
