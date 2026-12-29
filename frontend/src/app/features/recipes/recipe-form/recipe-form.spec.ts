import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';

import { Catalog, CatalogIngredient } from '../../catalog/catalog.service';
import { RecipeForm } from './recipe-form';

const GRAM = { id: 1, name: 'Gram', symbol: 'g' };
const PINCH = { id: 2, name: 'Pinch', symbol: 'pinch' };
const FLOUR: CatalogIngredient = {
  id: 10,
  name: 'Wheat flour',
  category: { id: 1, name: 'Grains' },
  unit: GRAM,
  type: 'GENERIC',
  displayColor: null,
  quantityOptional: false,
  allergens: [{ id: 1, name: 'Gluten' }],
};
const SALT: CatalogIngredient = {
  ...FLOUR,
  id: 11,
  name: 'Salt',
  unit: PINCH,
  quantityOptional: true,
  allergens: [],
};

const CATALOG: Catalog = {
  mealTypes: [{ id: 1, name: 'Breakfast' }],
  dishTypes: [{ id: 2, name: 'Pancakes' }],
  dietTypes: [
    { id: 3, name: 'Vegetarian' },
    { id: 4, name: 'Non-lenten' },
  ],
  ingredientCategories: [],
  allergens: [],
  units: [GRAM, PINCH],
  ingredients: [FLOUR, SALT],
};

describe('RecipeForm', () => {
  let fixture: ComponentFixture<RecipeForm>;
  let element: HTMLElement;
  let http: HttpTestingController;
  let router: Router;

  beforeEach(async () => {
    vi.stubGlobal(
      'URL',
      Object.assign(URL, { createObjectURL: vi.fn(() => 'blob:photo'), revokeObjectURL: vi.fn() }),
    );
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    fixture = TestBed.createComponent(RecipeForm);
    element = fixture.nativeElement as HTMLElement;
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    await fixture.whenStable();
    http.expectOne('/api/catalog').flush(CATALOG);
    http.expectOne('/api/profile/me').flush({
      username: 'chef',
      profileImage: null,
      region: 'Belgrade',
      biography: null,
      publishedRecipes: 0,
    });
    await fixture.whenStable();
  });

  afterEach(() => {
    http.verify();
    vi.unstubAllGlobals();
  });

  const form = () => fixture.componentInstance['form'];
  const png = (size = 10) => new File([new Uint8Array(size)], 'dish.png', { type: 'image/png' });

  async function choosePhoto(file: File) {
    const input = element.querySelector<HTMLInputElement>('input[type="file"]')!;
    Object.defineProperty(input, 'files', { value: [file], configurable: true });
    input.dispatchEvent(new Event('change'));
    await fixture.whenStable();
  }

  async function fillValid() {
    form().patchValue({
      title: ' Pancakes ',
      mealTypeId: 1,
      dishTypeId: 2,
      dietTypeIds: [3, 4],
      servings: 4,
      hours: 0,
      minutes: 30,
    });
    await choosePhoto(png());
  }

  async function submit() {
    element.querySelector('form')!.dispatchEvent(new Event('submit'));
    await fixture.whenStable();
  }

  it('should show the region the recipe will be published with', () => {
    expect(element.textContent).toContain('Published with your current region: Belgrade');
  });

  it('should not publish an empty form and should say what is missing', async () => {
    await submit();

    http.expectNone('/api/recipes');
    const text = element.textContent;
    for (const part of [
      'Enter a title',
      'Choose a meal type',
      'Choose a dish type',
      'Choose at least one diet type',
      'Enter the number of servings',
      'Enter the total time',
      'Choose a photo',
    ]) {
      expect(text).toContain(part);
    }
  });

  it('should refuse a photo that is not an image or is too large', async () => {
    await choosePhoto(new File(['x'], 'notes.txt', { type: 'text/plain' }));
    expect(element.textContent).toContain('PNG, JPEG, WebP or GIF');

    await choosePhoto(png(3 * 1024 * 1024));
    expect(element.textContent).toContain('too large');
    expect(element.querySelector('img')).toBeNull();
  });

  it('should publish a valid recipe with the time in seconds and open it', async () => {
    const navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    await fillValid();
    expect(element.querySelector('img')?.getAttribute('src')).toBe('blob:photo');

    await submit();

    const request = http.expectOne('/api/recipes');
    const body = request.request.body as FormData;
    expect(body.get('photo')).toBeInstanceOf(File);
    expect(JSON.parse(await (body.get('recipe') as Blob).text())).toEqual({
      title: 'Pancakes',
      mealTypeId: 1,
      dishTypeId: 2,
      dietTypeIds: [3, 4],
      servings: 4,
      totalTimeSeconds: 1800,
      ingredients: [],
    });
    request.flush({ id: 9 });
    await fixture.whenStable();

    expect(navigate).toHaveBeenCalledWith(['/recipes', 9]);
  });

  function add(ingredient: CatalogIngredient) {
    fixture.componentInstance['addIngredient']({ option: { value: ingredient } } as never);
    return fixture.whenStable();
  }

  const quantityInputs = () =>
    Array.from(element.querySelectorAll<HTMLInputElement>('input[formcontrolname="quantity"]'));

  it('should list only the ingredients that match what was typed', async () => {
    fixture.componentInstance['search'].setValue('sal');
    await fixture.whenStable();
    expect(fixture.componentInstance['matches']().map((i) => i.name)).toEqual(['Salt']);

    await add(SALT);
    fixture.componentInstance['search'].setValue('');
    await fixture.whenStable();
    expect(fixture.componentInstance['matches']().map((i) => i.name)).toEqual(['Wheat flour']);
  });

  it('should add an ingredient with its own unit and let it be removed', async () => {
    await add(FLOUR);
    await add(SALT);

    expect(element.querySelectorAll('.line').length).toBe(2);
    expect(element.querySelector('.line .name')?.textContent).toBe('Wheat flour');
    expect(element.textContent).toContain('Optional');

    (element.querySelector('button[aria-label="Remove Wheat flour"]') as HTMLButtonElement).click();
    await fixture.whenStable();
    expect(element.querySelectorAll('.line').length).toBe(1);
    expect(element.querySelector('.line .name')?.textContent).toBe('Salt');
  });

  it('should show the allergens of the chosen ingredients and update them', async () => {
    await add(FLOUR);
    expect(element.querySelector('.allergens')?.textContent).toContain('Allergens: Gluten');

    await add(SALT);
    expect(element.querySelector('.allergens')?.textContent).toContain('Allergens: Gluten');

    fixture.componentInstance['removeIngredient'](0);
    await fixture.whenStable();
    expect(element.querySelector('.allergens')?.textContent).toContain('No known allergens');

    fixture.componentInstance['removeIngredient'](0);
    await fixture.whenStable();
    expect(element.querySelector('.allergens')).toBeNull();
  });

  it('should not publish an ingredient without a quantity unless it allows that', async () => {
    await fillValid();
    await add(FLOUR);
    await submit();

    http.expectNone('/api/recipes');
    expect(element.textContent).toContain('Enter a quantity');

    fixture.componentInstance['removeIngredient'](0);
    await add(SALT);
    await submit();
    http.expectOne('/api/recipes');
  });

  it('should send the ingredients with quantities, units and salt to taste', async () => {
    vi.spyOn(router, 'navigate').mockResolvedValue(true);
    await fillValid();
    await add(FLOUR);
    await add(SALT);
    quantityInputs()[0].value = '500';
    quantityInputs()[0].dispatchEvent(new Event('input'));
    await submit();

    const request = http.expectOne('/api/recipes');
    const sent = JSON.parse(
      await ((request.request.body as FormData).get('recipe') as Blob).text(),
    );
    expect(sent.ingredients).toEqual([
      { ingredientId: 10, quantity: 500, unitId: 1 },
      { ingredientId: 11, quantity: null, unitId: 2 },
    ]);
    request.flush({ id: 9 });
  });

  it('should show a server error under the ingredient it belongs to', async () => {
    await fillValid();
    await add(FLOUR);
    quantityInputs()[0].value = '5';
    quantityInputs()[0].dispatchEvent(new Event('input'));
    await submit();

    http
      .expectOne('/api/recipes')
      .flush(
        { errors: { 'ingredients[0].quantity': 'Use at most 3 decimals' } },
        { status: 400, statusText: 'Bad' },
      );
    await fixture.whenStable();

    expect(element.querySelector('.line mat-error')?.textContent).toContain('at most 3 decimals');
  });

  it('should show a server error under its field', async () => {
    await fillValid();
    await submit();

    http
      .expectOne('/api/recipes')
      .flush(
        { errors: { title: 'Use at most 150 characters' } },
        { status: 400, statusText: 'Bad' },
      );
    await fixture.whenStable();

    expect(element.textContent).toContain('Use at most 150 characters');
  });

  it('should say so when publishing fails', async () => {
    await fillValid();
    await submit();

    http.expectOne('/api/recipes').flush(null, { status: 500, statusText: 'Error' });
    await fixture.whenStable();

    expect(element.querySelector('[role="alert"]')?.textContent).toContain("couldn't publish");
  });
});
