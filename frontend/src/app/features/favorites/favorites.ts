import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { RouterLink } from '@angular/router';

import { Pager } from '../../core/pager/pager';
import { formatDuration } from '../recipes/duration';
import { RecipeService, RecipeSummary } from '../recipes/recipe.service';

/** My private list of favorite recipes. The server only ever answers with my own. */
@Component({
  selector: 'app-favorites',
  imports: [RouterLink, MatButtonModule, MatIconModule, MatProgressSpinnerModule, Pager],
  templateUrl: './favorites.html',
  styleUrl: './favorites.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Favorites implements OnInit {
  private readonly recipeService = inject(RecipeService);

  protected readonly recipes = signal<RecipeSummary[] | null>(null);
  protected readonly failed = signal(false);
  protected readonly page = signal(1);
  protected readonly totalPages = signal(0);
  protected readonly formatDuration = formatDuration;

  ngOnInit(): void {
    this.load();
  }

  protected load(page = 1): void {
    this.failed.set(false);
    this.recipes.set(null);
    this.recipeService.favorites(page).subscribe({
      next: (result) => {
        this.recipes.set(result.items);
        this.page.set(result.page);
        this.totalPages.set(result.totalPages);
      },
      error: () => this.failed.set(true),
    });
  }
}
