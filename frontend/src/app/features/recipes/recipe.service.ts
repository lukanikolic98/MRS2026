import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { CatalogItem, CatalogUnit, PreparationType } from '../catalog/catalog.service';

export interface NewRecipe {
  title: string;
  mealTypeId: number;
  dishTypeId: number;
  dietTypeIds: number[];
  servings: number;
  /** The whole preparation in seconds. */
  totalTimeSeconds: number;
  ingredients: NewRecipeIngredient[];
  /** In the order of the preparation. */
  steps: NewRecipeStep[];
  /** Optional. Null or left out when there is none. */
  story: string | null;
}

export interface NewRecipeStep {
  title: string | null;
  text: string;
  /** The code of a preparation type. */
  preparationType: string;
  /** Null only for types that do not need one. */
  durationSeconds: number | null;
}

export interface RecipeStep {
  /** Starts at 1. */
  position: number;
  title: string | null;
  text: string;
  preparationType: PreparationType;
  durationSeconds: number | null;
  /** Image URLs, in the order they were added. */
  photos: string[];
}

export interface NewRecipeIngredient {
  ingredientId: number;
  /** Null only for ingredients that allow it, like salt to taste. */
  quantity: number | null;
  unitId: number;
}

/** What a list of recipes shows about each one. */
export interface RecipeSummary {
  id: number;
  title: string;
  mealType: CatalogItem;
  dishType: CatalogItem;
  dietTypes: CatalogItem[];
  servings: number;
  totalTimeSeconds: number;
  mainPhoto: string;
  createdAt: string;
}

export interface RecipeIngredient {
  ingredientId: number;
  name: string;
  /** The text color of a branded ingredient. */
  displayColor: string | null;
  quantity: number | null;
  unit: CatalogUnit;
}

export interface Recipe {
  id: number;
  title: string;
  author: string;
  mealType: CatalogItem;
  dishType: CatalogItem;
  dietTypes: CatalogItem[];
  servings: number;
  totalTimeSeconds: number;
  mainPhoto: string;
  /** The author's region when the recipe was published. Null when they had none. */
  region: string | null;
  ingredients: RecipeIngredient[];
  /** Worked out by the server from the ingredients. */
  allergens: CatalogItem[];
  steps: RecipeStep[];
  /** The story behind the recipe. Null when the author wrote none. */
  story: string | null;
  /** Additional photos, in the order they were added. */
  photos: string[];
  createdAt: string;
}

@Injectable({ providedIn: 'root' })
export class RecipeService {
  private readonly http = inject(HttpClient);

  /** Publishes a recipe with its cover photo, the photos of its steps and additional photos. */
  create(
    recipe: NewRecipe,
    photo: File,
    stepPhotos: File[][] = [],
    extraPhotos: File[] = [],
  ): Observable<Recipe> {
    const body = new FormData();
    body.append('recipe', new Blob([JSON.stringify(recipe)], { type: 'application/json' }));
    body.append('photo', photo);
    extraPhotos.forEach((file) => body.append('extraPhotos', file));
    // The photos of the step at position i are the parts named stepPhotos[i].
    stepPhotos.forEach((files, index) =>
      files.forEach((file) => body.append(`stepPhotos[${index}]`, file)),
    );
    return this.http.post<Recipe>('/api/recipes', body);
  }

  /** The recipes on a profile, the newest first. */
  recipesOf(username: string): Observable<RecipeSummary[]> {
    return this.http.get<RecipeSummary[]>(`/api/profile/${encodeURIComponent(username)}/recipes`);
  }

  /** Deletes one of my recipes. */
  delete(id: number): Observable<void> {
    return this.http.delete<void>(`/api/recipes/${id}`);
  }

  recipe(id: number | string): Observable<Recipe> {
    return this.http.get<Recipe>(`/api/recipes/${id}`);
  }
}
