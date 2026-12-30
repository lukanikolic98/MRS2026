import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';

/** Asks the author to confirm a deletion. Closes with true when they agree. */
@Component({
  selector: 'app-delete-recipe-dialog',
  imports: [MatButtonModule, MatDialogModule],
  templateUrl: './delete-recipe-dialog.html',
  styleUrl: './delete-recipe-dialog.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class DeleteRecipeDialog {
  protected readonly recipe = inject<{ title: string }>(MAT_DIALOG_DATA);
}
