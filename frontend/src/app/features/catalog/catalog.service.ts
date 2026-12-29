import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export interface CatalogItem {
  id: number;
  name: string;
}

export interface CatalogUnit extends CatalogItem {
  symbol: string;
}

export interface CatalogIngredient extends CatalogItem {
  category: CatalogItem;
  unit: CatalogUnit;
  type: 'GENERIC' | 'BRANDED';
  /** Text color of a branded ingredient. Null for generic ones. */
  displayColor: string | null;
  /** True for ingredients like salt that can be used without a quantity. */
  quantityOptional: boolean;
  allergens: CatalogItem[];
}

/** A way to prepare a step of a recipe. */
export interface PreparationType {
  code: string;
  name: string;
  /** False for no-heat preparation and other. */
  durationRequired: boolean;
}

/** Everything a recipe can be described with. */
export interface Catalog {
  mealTypes: CatalogItem[];
  dishTypes: CatalogItem[];
  dietTypes: CatalogItem[];
  ingredientCategories: CatalogItem[];
  allergens: CatalogItem[];
  units: CatalogUnit[];
  ingredients: CatalogIngredient[];
  preparationTypes: PreparationType[];
}

@Injectable({ providedIn: 'root' })
export class CatalogService {
  private readonly http = inject(HttpClient);

  catalog(): Observable<Catalog> {
    return this.http.get<Catalog>('/api/catalog');
  }
}
