import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, effect, inject, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatChipsModule } from '@angular/material/chips';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';

import { formatDuration } from '../duration';
import { Recipe, RecipeService } from '../recipe.service';

/** A published recipe with its basic data. */
@Component({
  selector: 'app-recipe-details',
  imports: [
    RouterLink,
    MatButtonModule,
    MatCardModule,
    MatChipsModule,
    MatIconModule,
    MatProgressSpinnerModule,
    MatTooltipModule,
  ],
  templateUrl: './recipe-details.html',
  styleUrl: './recipe-details.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class RecipeDetails {
  private readonly recipes = inject(RecipeService);

  /** From the route, /recipes/:id. */
  readonly id = input.required<string>();

  protected readonly recipe = signal<Recipe | null>(null);
  protected readonly status = signal<'loading' | 'missing' | 'failed' | 'loaded'>('loading');
  protected readonly formatDuration = formatDuration;
  /** True while the favorite mark is being saved. */
  protected readonly savingFavorite = signal(false);
  protected readonly favoriteError = signal('');

  protected allergenNames(recipe: Recipe): string {
    return recipe.allergens.map((a) => a.name).join(', ');
  }

  constructor() {
    effect(() => this.load(this.id()));
  }

  /** Marks the recipe as a favorite, or takes the mark away. The page shows the new state once it is saved. */
  protected toggleFavorite(current: Recipe): void {
    if (this.savingFavorite()) {
      return;
    }
    this.savingFavorite.set(true);
    this.favoriteError.set('');
    const request = current.favorite
      ? this.recipes.unmarkFavorite(current.id)
      : this.recipes.markFavorite(current.id);
    request.subscribe({
      next: () => {
        this.recipe.update((recipe) =>
          recipe ? { ...recipe, favorite: !current.favorite } : recipe,
        );
        this.savingFavorite.set(false);
      },
      error: () => {
        this.favoriteError.set("We couldn't change your favorites. Please try again.");
        this.savingFavorite.set(false);
      },
    });
  }

  protected load(id = this.id()): void {
    this.recipe.set(null);
    this.status.set('loading');
    this.recipes.recipe(id).subscribe({
      next: (recipe) => {
        this.recipe.set(recipe);
        this.status.set('loaded');
      },
      error: (error: unknown) =>
        this.status.set(
          error instanceof HttpErrorResponse && error.status === 404 ? 'missing' : 'failed',
        ),
    });
  }
}
