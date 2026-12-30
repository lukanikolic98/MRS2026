import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';

import { AdminUser } from '../admin.service';

/** Asks for confirmation. Closes with true when the administrator agrees. */
@Component({
  selector: 'app-grant-admin-dialog',
  imports: [MatButtonModule, MatDialogModule],
  templateUrl: './grant-admin-dialog.html',
  styleUrl: './grant-admin-dialog.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class GrantAdminDialog {
  protected readonly user = inject<AdminUser>(MAT_DIALOG_DATA);
}
