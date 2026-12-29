import { ChangeDetectionStrategy, Component, effect, inject, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';

import { formatDuration } from '../../recipes/duration';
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

  readonly username = input.required<string>();
  /** Whether this is the signed-in user's own profile. Only then the list has the add, edit and delete actions. */
  readonly own = input(false);

  protected readonly recipes = signal<RecipeSummary[] | null>(null);
  protected readonly failed = signal(false);
  protected readonly formatDuration = formatDuration;

  constructor() {
    effect(() => this.load(this.username()));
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
