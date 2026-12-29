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
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';

import { formatDuration } from '../../recipes/duration';
import { DeleteRecipeDialog } from '../../recipes/delete-recipe-dialog/delete-recipe-dialog';
import { RecipeService, RecipeSummary } from '../../recipes/recipe.service';

/** The published recipes on a profile, the newest first. Opening one shows its page. */
@Component({
  selector: 'app-profile-recipes',
  imports: [RouterLink, MatButtonModule, MatIconModule, MatProgressSpinnerModule, MatTooltipModule],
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

  private removed(id: number): void {
    this.deleting.set(null);
    this.recipes.update((list) => list?.filter((recipe) => recipe.id !== id) ?? null);
    this.deleted.emit(id);
  }

  protected load(username = this.username()): void {
    this.recipes.set(null);
    this.failed.set(false);
    this.recipeService.recipesOf(username).subscribe({
      next: (recipes) => this.recipes.set(recipes),
      error: () => this.failed.set(true),
    });
  }
}
