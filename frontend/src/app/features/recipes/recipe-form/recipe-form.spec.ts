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
  preparationTypes: [
    { code: 'BAKING', name: 'Baking', durationRequired: true },
    { code: 'NO_HEAT', name: 'No-heat preparation', durationRequired: false },
    { code: 'OTHER', name: 'Other', durationRequired: false },
  ],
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
    const input = element.querySelector<HTMLInputElement>('.photo input[type="file"]')!;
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
      'Choose a cover photo',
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
      story: null,
      steps: [],
    });
    request.flush({ id: 9 });
    await fixture.whenStable();

    expect(navigate).toHaveBeenCalledWith(['/recipes', 9]);
  });

  function addStep(text: string, type: string | null, hours = 0, minutes = 0, title = '') {
    const component = fixture.componentInstance;
    component['addStep']();
    const steps = form().controls.steps;
    steps.at(steps.length - 1).patchValue({ title, text, preparationType: type, hours, minutes });
    return fixture.whenStable();
  }

  const stepTexts = () => form().controls.steps.controls.map((row) => row.controls.text.value);

  it('should add, reorder and remove steps', async () => {
    await addStep('Mix', 'NO_HEAT');
    await addStep('Rest', 'NO_HEAT');
    await addStep('Bake', 'BAKING', 0, 25);
    expect(element.querySelectorAll('.step').length).toBe(3);
    expect(element.textContent).toContain('Step 3');

    fixture.componentInstance['moveStep'](2, -1);
    fixture.componentInstance['moveStep'](0, -1);
    await fixture.whenStable();
    expect(stepTexts()).toEqual(['Mix', 'Bake', 'Rest']);

    fixture.componentInstance['moveStep'](2, 1);
    await fixture.whenStable();
    expect(stepTexts()).toEqual(['Mix', 'Bake', 'Rest']);

    const down = element.querySelector<HTMLButtonElement>('button[aria-label="Move step 1 down"]')!;
    down.click();
    await fixture.whenStable();
    expect(stepTexts()).toEqual(['Bake', 'Mix', 'Rest']);

    element.querySelector<HTMLButtonElement>('button[aria-label="Remove step 2"]')!.click();
    await fixture.whenStable();
    expect(stepTexts()).toEqual(['Bake', 'Rest']);
  });

  async function chooseStepPhotos(step: number, files: File[]) {
    const input = element.querySelectorAll<HTMLInputElement>('.step input[type="file"]')[step];
    Object.defineProperty(input, 'files', { value: files, configurable: true });
    input.dispatchEvent(new Event('change'));
    await fixture.whenStable();
  }

  const stepImages = (step: number) =>
    Array.from(element.querySelectorAll('.step')[step].querySelectorAll('.thumb img'));

  async function chooseExtraPhotos(files: File[]) {
    const input = element.querySelector<HTMLInputElement>('.extra-photos input[type="file"]')!;
    Object.defineProperty(input, 'files', { value: files, configurable: true });
    input.dispatchEvent(new Event('change'));
    await fixture.whenStable();
  }

  const extraImages = () => Array.from(element.querySelectorAll('.extra-photos .thumb img'));

  it('should send the story and the additional photos', async () => {
    vi.spyOn(router, 'navigate').mockResolvedValue(true);
    await fillValid();
    form().patchValue({ story: "  Grandma's recipe.  " });
    await chooseExtraPhotos([png(), png(20)]);
    expect(extraImages().length).toBe(2);
    await submit();

    const request = http.expectOne('/api/recipes');
    const body = request.request.body as FormData;
    expect(JSON.parse(await (body.get('recipe') as Blob).text()).story).toBe("Grandma's recipe.");
    expect(body.getAll('extraPhotos').length).toBe(2);
    request.flush({ id: 9 });
  });

  it('should publish without a story or additional photos', async () => {
    vi.spyOn(router, 'navigate').mockResolvedValue(true);
    await fillValid();
    form().patchValue({ story: '   ' });
    await submit();

    const request = http.expectOne('/api/recipes');
    const body = request.request.body as FormData;
    expect(JSON.parse(await (body.get('recipe') as Blob).text()).story).toBeNull();
    expect(body.getAll('extraPhotos').length).toBe(0);
    request.flush({ id: 9 });
  });

  it('should remove an additional photo and refuse bad ones', async () => {
    await chooseExtraPhotos([png(), png(20)]);
    element
      .querySelector<HTMLButtonElement>('button[aria-label="Remove additional photo 1"]')!
      .click();
    await fixture.whenStable();
    expect(extraImages().length).toBe(1);

    await chooseExtraPhotos([new File(['x'], 'notes.txt', { type: 'text/plain' })]);
    expect(element.textContent).toContain('PNG, JPEG, WebP or GIF');

    await chooseExtraPhotos(Array.from({ length: 12 }, () => png()));
    expect(extraImages().length).toBe(10);
    expect(element.textContent).toContain('Use at most 10 photos in all');
  });

  it('should not accept a story over 5000 characters', async () => {
    await fillValid();
    form().patchValue({ story: 'x'.repeat(5001) });
    await submit();

    http.expectNone('/api/recipes');
    expect(element.textContent).toContain('Use at most 5000 characters');
  });

  it('should add several photos to a step and remove one of them', async () => {
    await addStep('Mix', 'NO_HEAT');
    await addStep('Rest', 'NO_HEAT');

    await chooseStepPhotos(0, [png(), png(20)]);
    expect(stepImages(0).length).toBe(2);
    expect(stepImages(1).length).toBe(0);

    await chooseStepPhotos(0, [png(30)]);
    expect(stepImages(0).length).toBe(3);

    element
      .querySelector<HTMLButtonElement>('button[aria-label="Remove photo 2 of step 1"]')!
      .click();
    await fixture.whenStable();
    expect(stepImages(0).length).toBe(2);
    expect(URL.revokeObjectURL).toHaveBeenCalled();
  });

  it('should refuse step photos that are not images or are too large', async () => {
    await addStep('Mix', 'NO_HEAT');

    await chooseStepPhotos(0, [new File(['x'], 'notes.txt', { type: 'text/plain' })]);
    expect(element.textContent).toContain('PNG, JPEG, WebP or GIF');

    await chooseStepPhotos(0, [png(3 * 1024 * 1024)]);
    expect(element.textContent).toContain('too large');
    expect(stepImages(0).length).toBe(0);
  });

  it('should allow at most 10 photos for a step', async () => {
    await addStep('Mix', 'NO_HEAT');

    await chooseStepPhotos(
      0,
      Array.from({ length: 12 }, () => png()),
    );

    expect(stepImages(0).length).toBe(10);
    expect(element.textContent).toContain('Use at most 10 photos per step');
  });

  it('should keep the photos with their step when the steps are reordered', async () => {
    await addStep('Mix', 'NO_HEAT');
    await addStep('Rest', 'NO_HEAT');
    await chooseStepPhotos(0, [png(), png(20)]);

    fixture.componentInstance['moveStep'](0, 1);
    await fixture.whenStable();

    expect(stepTexts()).toEqual(['Rest', 'Mix']);
    expect(stepImages(0).length).toBe(0);
    expect(stepImages(1).length).toBe(2);
  });

  it('should send the photos of each step with the step they belong to', async () => {
    vi.spyOn(router, 'navigate').mockResolvedValue(true);
    await fillValid();
    await addStep('Mix', 'NO_HEAT');
    await addStep('Rest', 'NO_HEAT');
    await chooseStepPhotos(1, [png(), png(20)]);
    await submit();

    const request = http.expectOne('/api/recipes');
    const body = request.request.body as FormData;
    expect(body.getAll('stepPhotos[0]').length).toBe(0);
    expect(body.getAll('stepPhotos[1]').length).toBe(2);
    expect(body.getAll('stepPhotos[1]')[0]).toBeInstanceOf(File);
    request.flush({ id: 9 });
  });

  it('should show a step photo error that comes from the server', async () => {
    await fillValid();
    await addStep('Mix', 'NO_HEAT');
    await chooseStepPhotos(0, [png()]);
    await submit();

    http
      .expectOne('/api/recipes')
      .flush(
        { errors: { 'stepPhotos[0]': 'Use a PNG, JPEG, WebP or GIF image' } },
        { status: 400, statusText: 'Bad Request' },
      );
    await fixture.whenStable();

    expect(element.textContent).toContain('Use a PNG, JPEG, WebP or GIF image');
  });

  it('should keep what was typed in a step when the steps are reordered', async () => {
    await addStep('Mix', 'NO_HEAT', 0, 0, 'Dough');
    await addStep('Bake', 'BAKING', 1, 5);

    fixture.componentInstance['moveStep'](1, -1);
    await fixture.whenStable();

    const first = form().controls.steps.at(0).getRawValue();
    expect(first).toEqual({
      photos: [],
      title: '',
      text: 'Bake',
      preparationType: 'BAKING',
      hours: 1,
      minutes: 5,
    });
    const inputs = element.querySelectorAll<HTMLTextAreaElement>('.step textarea');
    expect(inputs[0].value).toBe('Bake');
    expect(inputs[1].value).toBe('Mix');
  });

  it('should add up the step times and not let the total time be changed', async () => {
    form().patchValue({ hours: 0, minutes: 20 });
    await addStep('Mix', 'NO_HEAT');
    expect(form().controls.minutes.enabled).toBe(true);

    await addStep('Rest', 'OTHER', 1, 10);
    await addStep('Bake', 'BAKING', 0, 35);

    expect(form().controls.hours.value).toBe(1);
    expect(form().controls.minutes.value).toBe(45);
    expect(form().controls.hours.disabled).toBe(true);
    expect(form().controls.minutes.disabled).toBe(true);
    expect(element.textContent).toContain('Added up from the steps');
    expect(
      element.querySelector<HTMLInputElement>('input[formcontrolname="minutes"]')?.disabled,
    ).toBe(true);
  });

  it('should give the typed time back when the step times are removed', async () => {
    form().patchValue({ hours: 0, minutes: 20 });
    await addStep('Bake', 'BAKING', 0, 35);
    expect(form().controls.minutes.value).toBe(35);

    form().controls.steps.at(0).patchValue({ minutes: 0, preparationType: 'NO_HEAT' });
    await fixture.whenStable();

    expect(form().controls.minutes.enabled).toBe(true);
    expect(form().controls.hours.value).toBe(0);
    expect(form().controls.minutes.value).toBe(20);
    expect(element.textContent).not.toContain('Added up from the steps');
  });

  it('should publish the sum of the step times as the total time', async () => {
    vi.spyOn(router, 'navigate').mockResolvedValue(true);
    await fillValid();
    await addStep('Bake', 'BAKING', 0, 45);
    await submit();

    const request = http.expectOne('/api/recipes');
    const sent = JSON.parse(
      await ((request.request.body as FormData).get('recipe') as Blob).text(),
    );
    expect(sent.totalTimeSeconds).toBe(2700);
    request.flush({ id: 9 });
  });

  it('should refuse step times that add up to more than 30 days', async () => {
    await fillValid();
    for (let i = 0; i < 8; i++) {
      await addStep('Wait', 'OTHER', 99, 0);
    }
    await submit();

    http.expectNone('/api/recipes');
    expect(element.textContent).toContain('The steps add up to more than 30 days');
  });

  it('should require a duration for a baking step but not for a no-heat step', async () => {
    await fillValid();
    await addStep('Bake', 'BAKING');
    await submit();

    http.expectNone('/api/recipes');
    expect(element.textContent).toContain('Enter a duration');

    form().controls.steps.at(0).patchValue({ preparationType: 'NO_HEAT' });
    await fixture.whenStable();
    expect(element.textContent).not.toContain('Enter a duration');
    expect(element.textContent).toContain('Optional');
  });

  it('should ask for the text and the type of a step', async () => {
    await fillValid();
    await addStep('  ', null);
    await submit();

    http.expectNone('/api/recipes');
    expect(element.textContent).toContain('Describe the step');
    expect(element.textContent).toContain('Choose a preparation type');
  });

  it('should send the steps in order with their durations in seconds', async () => {
    vi.spyOn(router, 'navigate').mockResolvedValue(true);
    await fillValid();
    await addStep(' Mix ', 'NO_HEAT', 0, 0, ' Dough ');
    await addStep('Bake', 'BAKING', 1, 5);
    await submit();

    const request = http.expectOne('/api/recipes');
    const sent = JSON.parse(
      await ((request.request.body as FormData).get('recipe') as Blob).text(),
    );
    expect(sent.steps).toEqual([
      { title: 'Dough', text: 'Mix', preparationType: 'NO_HEAT', durationSeconds: null },
      { title: null, text: 'Bake', preparationType: 'BAKING', durationSeconds: 3900 },
    ]);
    request.flush({ id: 9 });
  });

  it('should show a step error that comes from the server', async () => {
    await fillValid();
    await addStep('Bake', 'BAKING', 0, 10);
    await submit();

    http
      .expectOne('/api/recipes')
      .flush(
        { errors: { 'steps[0].text': 'Use at most 2000 characters' } },
        { status: 400, statusText: 'Bad Request' },
      );
    await fixture.whenStable();

    expect(element.textContent).toContain('Use at most 2000 characters');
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
