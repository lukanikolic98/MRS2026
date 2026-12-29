import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, effect, inject, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatChipsModule } from '@angular/material/chips';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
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

  protected allergenNames(recipe: Recipe): string {
    return recipe.allergens.map((a) => a.name).join(', ');
  }

  constructor() {
    effect(() => this.load(this.id()));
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
