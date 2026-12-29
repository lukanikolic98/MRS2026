import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { RouterLink } from '@angular/router';

import { formatDuration } from '../recipes/duration';
import { RecipeService, RecipeSummary } from '../recipes/recipe.service';

/** My private list of favorite recipes. The server only ever answers with my own. */
@Component({
  selector: 'app-favorites',
  imports: [RouterLink, MatButtonModule, MatIconModule, MatProgressSpinnerModule],
  templateUrl: './favorites.html',
  styleUrl: './favorites.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Favorites implements OnInit {
  private readonly recipeService = inject(RecipeService);

  protected readonly recipes = signal<RecipeSummary[] | null>(null);
  protected readonly failed = signal(false);
  protected readonly formatDuration = formatDuration;

  ngOnInit(): void {
    this.load();
  }

  protected load(): void {
    this.failed.set(false);
    this.recipes.set(null);
    this.recipeService.favorites().subscribe({
      next: (recipes) => this.recipes.set(recipes),
      error: () => this.failed.set(true),
    });
  }
}
