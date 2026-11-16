import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';

export interface ConfirmDialogData {
  title: string;
  message: string;
  confirmText?: string;
  danger?: boolean;
}

/**
 * Generic "Are you sure?" dialog. Open it with MatDialog and read the result:
 *   dialog.open(ConfirmDialog, { data }).afterClosed().subscribe(confirmed => ...)
 * The dialog closes with `true` when confirmed and `undefined` otherwise.
 */
@Component({
  selector: 'app-confirm-dialog',
  imports: [MatDialogModule, MatButtonModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <h2 mat-dialog-title>{{ data.title }}</h2>
    <mat-dialog-content><p>{{ data.message }}</p></mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Cancel</button>
      <button mat-flat-button [class.danger]="data.danger" [mat-dialog-close]="true" cdkFocusInitial>
        {{ data.confirmText ?? 'Confirm' }}
      </button>
    </mat-dialog-actions>
  `,
  styles: `.danger { --mat-button-filled-container-color: #b42318; }`,
})
export class ConfirmDialog {
  /** Data passed by the opener, injected via a DI token. */
  readonly data = inject<ConfirmDialogData>(MAT_DIALOG_DATA);
}
