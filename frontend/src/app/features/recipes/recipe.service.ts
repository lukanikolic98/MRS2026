import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { CatalogItem } from '../catalog/catalog.service';

export interface NewRecipe {
  title: string;
  mealTypeId: number;
  dishTypeId: number;
  dietTypeIds: number[];
  servings: number;
  /** The whole preparation in seconds. */
  totalTimeSeconds: number;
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
  createdAt: string;
}

@Injectable({ providedIn: 'root' })
export class RecipeService {
  private readonly http = inject(HttpClient);

  /** Publishes a recipe with its main photo. */
  create(recipe: NewRecipe, photo: File): Observable<Recipe> {
    const body = new FormData();
    body.append('recipe', new Blob([JSON.stringify(recipe)], { type: 'application/json' }));
    body.append('photo', photo);
    return this.http.post<Recipe>('/api/recipes', body);
  }

  recipe(id: number | string): Observable<Recipe> {
    return this.http.get<Recipe>(`/api/recipes/${id}`);
  }
}
