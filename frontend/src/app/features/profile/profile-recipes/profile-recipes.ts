import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  effect,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { RouterLink } from '@angular/router';

import { formatDuration } from '../../recipes/duration';
import { DeleteRecipeDialog } from '../../recipes/delete-recipe-dialog/delete-recipe-dialog';
import { Pager } from '../../../core/pager/pager';
import { RecipeService, RecipeSummary } from '../../recipes/recipe.service';

/** The published recipes on a profile, the newest first. Opening one shows its page. */
@Component({
  selector: 'app-profile-recipes',
  imports: [RouterLink, MatButtonModule, MatIconModule, MatProgressSpinnerModule, Pager],
  templateUrl: './profile-recipes.html',
  styleUrl: './profile-recipes.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ProfileRecipes {
  private readonly recipeService = inject(RecipeService);
  private readonly dialog = inject(MatDialog);

  readonly username = input.required<string>();
  /** Whether this is the signed-in user's own profile. Only then the list has the add, edit and delete actions. */
  readonly own = input(false);

  protected readonly recipes = signal<RecipeSummary[] | null>(null);
  protected readonly failed = signal(false);
  protected readonly page = signal(1);
  protected readonly totalPages = signal(0);
  /** The recipe that is being deleted. Its delete button waits until it is done. */
  protected readonly deleting = signal<number | null>(null);
  protected readonly deleteError = signal('');
  /** Emits when one of the recipes was deleted, so the page can update its count. */
  readonly deleted = output<number>();
  protected readonly formatDuration = formatDuration;

  constructor() {
    effect(() => this.load(this.username()));
  }

  /** Asks first. Only when the author agrees is the recipe deleted. */
  protected confirmDelete(recipe: RecipeSummary): void {
    this.deleteError.set('');
    this.dialog
      .open(DeleteRecipeDialog, { data: { title: recipe.title } })
      .afterClosed()
      .subscribe((confirmed) => {
        if (confirmed === true) {
          this.delete(recipe);
        }
      });
  }

  private delete(recipe: RecipeSummary): void {
    this.deleting.set(recipe.id);
    this.recipeService.delete(recipe.id).subscribe({
      next: () => this.removed(recipe.id),
      error: (error: unknown) => {
        this.deleting.set(null);
        if (error instanceof HttpErrorResponse && error.status === 404) {
          // Already gone, which is what was wanted.
          this.removed(recipe.id);
        } else {
          this.deleteError.set(`We couldn't delete ${recipe.title}. Please try again.`);
        }
      },
    });
  }

  /** The page is loaded again, so it fills up from the next page and an emptied last page steps back. */
  private removed(id: number): void {
    this.deleting.set(null);
    this.deleted.emit(id);
    this.load(this.username(), this.page(), false);
  }

  protected load(username = this.username(), page = 1, showSpinner = true): void {
    if (showSpinner) {
      this.recipes.set(null);
    }
    this.failed.set(false);
    this.recipeService.recipesOf(username, page).subscribe({
      next: (result) => {
        this.recipes.set(result.items);
        // The server answers with the page it really gave, for example the last one.
        this.page.set(result.page);
        this.totalPages.set(result.totalPages);
      },
      error: () => this.failed.set(true),
    });
  }
}
