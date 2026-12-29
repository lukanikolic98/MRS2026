import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { Catalog } from './catalog';
import { Catalog as CatalogData } from './catalog.service';

const GRAM = { id: 1, name: 'Gram', symbol: 'g' };
const CATALOG: CatalogData = {
  mealTypes: [{ id: 1, name: 'Breakfast' }],
  dishTypes: [{ id: 1, name: 'Soup' }],
  dietTypes: [{ id: 1, name: 'Vegan' }],
  ingredientCategories: [{ id: 1, name: 'Dairy' }],
  allergens: [{ id: 1, name: 'Milk' }],
  units: [GRAM],
  preparationTypes: [],
  ingredients: [
    {
      id: 1,
      name: 'Butter',
      category: { id: 1, name: 'Dairy' },
      unit: GRAM,
      type: 'GENERIC',
      displayColor: null,
      quantityOptional: false,
      allergens: [{ id: 1, name: 'Milk' }],
    },
    {
      id: 2,
      name: 'Nutella',
      category: { id: 2, name: 'Sweeteners' },
      unit: GRAM,
      type: 'BRANDED',
      displayColor: '#8B3A1A',
      quantityOptional: false,
      allergens: [],
    },
  ],
};

describe('Catalog', () => {
  let fixture: ComponentFixture<Catalog>;
  let element: HTMLElement;
  let http: HttpTestingController;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    fixture = TestBed.createComponent(Catalog);
    element = fixture.nativeElement as HTMLElement;
    http = TestBed.inject(HttpTestingController);
    await fixture.whenStable();
  });

  afterEach(() => http.verify());

  async function show() {
    http.expectOne('/api/catalog').flush(CATALOG);
    await fixture.whenStable();
  }

  it('should list the types, categories and allergens', async () => {
    await show();

    const text = element.textContent;
    for (const name of ['Meal types', 'Breakfast', 'Dish types', 'Soup', 'Diet types', 'Vegan']) {
      expect(text).toContain(name);
    }
    expect(text).toContain('Ingredient categories');
    expect(text).toContain('Allergens');
  });

  it('should show each ingredient with its unit and allergens', async () => {
    await show();

    const rows = element.querySelectorAll('tbody tr');
    expect(rows[0].textContent).toContain('Butter');
    expect(rows[0].textContent).toContain('Gram (g)');
    expect(rows[0].textContent).toContain('Milk');
    expect(rows[1].textContent).toContain('None');
  });

  it('should mark a branded ingredient and show it in its color', async () => {
    await show();

    const brand = element.querySelectorAll('tbody tr')[1];
    expect(brand.textContent).toContain('Branded');
    expect((brand.querySelector('td span') as HTMLElement).style.color).toBe('rgb(139, 58, 26)');
    expect(element.querySelector('tbody tr td span')?.getAttribute('style')).toBeNull();
  });

  it('should filter ingredients by name, category or allergen', async () => {
    await show();
    const input = element.querySelector('input')!;

    input.value = 'milk';
    input.dispatchEvent(new Event('input'));
    await fixture.whenStable();
    expect(element.querySelectorAll('tbody tr').length).toBe(1);

    input.value = 'zzz';
    input.dispatchEvent(new Event('input'));
    await fixture.whenStable();
    expect(element.textContent).toContain('No ingredients match');
  });

  it('should offer a retry when loading fails', async () => {
    http.expectOne('/api/catalog').flush(null, { status: 500, statusText: 'Error' });
    await fixture.whenStable();
    expect(element.querySelector('[role="alert"]')?.textContent).toContain("couldn't load");

    element.querySelector('button')!.click();
    http.expectOne('/api/catalog').flush(CATALOG);
  });
});
