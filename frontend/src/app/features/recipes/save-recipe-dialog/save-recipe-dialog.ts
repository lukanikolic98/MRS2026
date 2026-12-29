import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';

/** Asks the author to confirm the changes to a recipe. Closes with true when they agree. */
@Component({
  selector: 'app-save-recipe-dialog',
  imports: [MatButtonModule, MatDialogModule],
  templateUrl: './save-recipe-dialog.html',
  styleUrl: './save-recipe-dialog.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class SaveRecipeDialog {
  protected readonly recipe = inject<{ title: string }>(MAT_DIALOG_DATA);
}
