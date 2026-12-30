import { HttpClient, HttpParams } from '@angular/common/http';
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
  /** Only when editing. The additional photos of the recipe that stay. */
  keepPhotos?: string[];
}

export interface NewRecipeStep {
  title: string | null;
  text: string;
  /** The code of a preparation type. */
  preparationType: string;
  /** Null only for types that do not need one. */
  durationSeconds: number | null;
  /** Only when editing. The photos of this step that stay. */
  keepPhotos?: string[];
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

/** One page of a list. The first page is 1. */
export interface Page<T> {
  items: T[];
  page: number;
  totalPages: number;
  totalItems: number;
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
  /** Whether I marked the recipe as a favorite. */
  favorite: boolean;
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
    return this.http.post<Recipe>(
      '/api/recipes',
      this.body(recipe, photo, stepPhotos, extraPhotos),
    );
  }

  /**
   * Saves the changes to one of my recipes. Without a new cover photo the recipe keeps its cover.
   * The photos that stay are named in the recipe, the new ones are sent as files.
   */
  update(
    id: number,
    recipe: NewRecipe,
    photo: File | null,
    stepPhotos: File[][] = [],
    extraPhotos: File[] = [],
  ): Observable<Recipe> {
    return this.http.put<Recipe>(
      `/api/recipes/${id}`,
      this.body(recipe, photo, stepPhotos, extraPhotos),
    );
  }

  private body(
    recipe: NewRecipe,
    photo: File | null,
    stepPhotos: File[][],
    extraPhotos: File[],
  ): FormData {
    const body = new FormData();
    body.append('recipe', new Blob([JSON.stringify(recipe)], { type: 'application/json' }));
    if (photo) {
      body.append('photo', photo);
    }
    extraPhotos.forEach((file) => body.append('extraPhotos', file));
    // The photos of the step at position i are the parts named stepPhotos[i].
    stepPhotos.forEach((files, index) =>
      files.forEach((file) => body.append(`stepPhotos[${index}]`, file)),
    );
    return body;
  }

  /** One page of the recipes on a profile, the newest first. */
  recipesOf(username: string, page = 1): Observable<Page<RecipeSummary>> {
    return this.http.get<Page<RecipeSummary>>(
      `/api/profile/${encodeURIComponent(username)}/recipes`,
      { params: new HttpParams().set('page', page) },
    );
  }

  /** Deletes one of my recipes. */
  delete(id: number): Observable<void> {
    return this.http.delete<void>(`/api/recipes/${id}`);
  }

  /** Marks a recipe as one of my favorites. Doing it again changes nothing. */
  markFavorite(id: number): Observable<void> {
    return this.http.put<void>(`/api/recipes/${id}/favorite`, null);
  }

  /** One page of the recipes I marked as favorites, the one marked last first. */
  favorites(page = 1): Observable<Page<RecipeSummary>> {
    return this.http.get<Page<RecipeSummary>>('/api/favorites', {
      params: new HttpParams().set('page', page),
    });
  }

  unmarkFavorite(id: number): Observable<void> {
    return this.http.delete<void>(`/api/recipes/${id}/favorite`);
  }

  recipe(id: number | string): Observable<Recipe> {
    return this.http.get<Recipe>(`/api/recipes/${id}`);
  }
}
