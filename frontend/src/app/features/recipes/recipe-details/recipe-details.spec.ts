import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { Recipe } from '../recipe.service';
import { RecipeDetails } from './recipe-details';

const RECIPE: Recipe = {
  id: 7,
  title: 'Pancakes',
  author: 'chef',
  mealType: { id: 1, name: 'Breakfast' },
  dishType: { id: 2, name: 'Pancakes' },
  dietTypes: [{ id: 3, name: 'Vegetarian' }],
  servings: 4,
  totalTimeSeconds: 5400,
  mainPhoto: '/api/images/p.png',
  region: 'Belgrade',
  ingredients: [
    {
      ingredientId: 1,
      name: 'Wheat flour',
      displayColor: null,
      quantity: 500,
      unit: { id: 1, name: 'Gram', symbol: 'g' },
    },
    {
      ingredientId: 2,
      name: 'Salt',
      displayColor: null,
      quantity: null,
      unit: { id: 2, name: 'Pinch', symbol: 'pinch' },
    },
    {
      ingredientId: 3,
      name: 'Nutella',
      displayColor: '#8B3A1A',
      quantity: 100,
      unit: { id: 1, name: 'Gram', symbol: 'g' },
    },
  ],
  allergens: [
    { id: 1, name: 'Gluten' },
    { id: 2, name: 'Milk' },
  ],
  steps: [
    {
      position: 1,
      title: 'Make the batter',
      text: 'Whisk the flour and the milk.',
      preparationType: { code: 'NO_HEAT', name: 'No-heat preparation', durationRequired: false },
      durationSeconds: null,
      photos: ['/api/images/a.png', '/api/images/b.png'],
    },
    {
      position: 2,
      title: null,
      text: 'Fry until golden.',
      preparationType: { code: 'FRYING', name: 'Frying', durationRequired: true },
      durationSeconds: 900,
      photos: [],
    },
  ],
  story: 'My grandmother made it\nevery Sunday.',
  photos: ['/api/images/x.png', '/api/images/y.png'],
  createdAt: '2026-12-17T10:00:00Z',
  favorite: false,
};

describe('RecipeDetails', () => {
  let fixture: ComponentFixture<RecipeDetails>;
  let element: HTMLElement;
  let http: HttpTestingController;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    fixture = TestBed.createComponent(RecipeDetails);
    fixture.componentRef.setInput('id', '7');
    element = fixture.nativeElement as HTMLElement;
    http = TestBed.inject(HttpTestingController);
    await fixture.whenStable();
  });

  afterEach(() => http.verify());

  it('should show the basic data of the recipe', async () => {
    http.expectOne('/api/recipes/7').flush(RECIPE);
    await fixture.whenStable();

    expect(element.querySelector('h1')?.textContent).toBe('Pancakes');
    expect(element.querySelector('img.photo')?.getAttribute('src')).toBe('/api/images/p.png');
    expect(element.querySelector('.author a')?.getAttribute('href')).toBe('/users/chef');
    const text = element.textContent;
    for (const part of ['Belgrade', 'Breakfast', 'Vegetarian', '1 h 30 min', '4']) {
      expect(text).toContain(part);
    }
  });

  const heart = () => element.querySelector<HTMLButtonElement>('button.favorite')!;

  it('should show whether the recipe is a favorite and mark it', async () => {
    http.expectOne('/api/recipes/7').flush(RECIPE);
    await fixture.whenStable();
    expect(heart().getAttribute('aria-pressed')).toBe('false');
    expect(heart().getAttribute('aria-label')).toBe('Add to favorites');

    heart().click();
    await fixture.whenStable();
    expect(heart().disabled).toBe(true);
    http.expectOne({ method: 'PUT', url: '/api/recipes/7/favorite' }).flush(null, {
      status: 204,
      statusText: 'No Content',
    });
    await fixture.whenStable();

    expect(heart().getAttribute('aria-pressed')).toBe('true');
    expect(heart().getAttribute('aria-label')).toBe('Remove from favorites');
    expect(heart().disabled).toBe(false);
  });

  it('should open a recipe that is already a favorite and unmark it', async () => {
    http.expectOne('/api/recipes/7').flush({ ...RECIPE, favorite: true });
    await fixture.whenStable();
    expect(heart().getAttribute('aria-pressed')).toBe('true');

    heart().click();
    http.expectOne({ method: 'DELETE', url: '/api/recipes/7/favorite' }).flush(null, {
      status: 204,
      statusText: 'No Content',
    });
    await fixture.whenStable();

    expect(heart().getAttribute('aria-pressed')).toBe('false');
    expect(heart().getAttribute('aria-label')).toBe('Add to favorites');
  });

  it('should keep the state and say so when the favorite cannot be changed', async () => {
    http.expectOne('/api/recipes/7').flush(RECIPE);
    await fixture.whenStable();

    heart().click();
    http.expectOne('/api/recipes/7/favorite').flush(null, { status: 500, statusText: 'Error' });
    await fixture.whenStable();

    expect(heart().getAttribute('aria-pressed')).toBe('false');
    expect(heart().disabled).toBe(false);
    expect(element.querySelector('[role="alert"]')?.textContent).toContain(
      "We couldn't change your favorites",
    );
  });

  it('should list the ingredients with quantities, salt to taste and brand colors', async () => {
    http.expectOne('/api/recipes/7').flush(RECIPE);
    await fixture.whenStable();

    const lines = Array.from(element.querySelectorAll('.ingredients li'), (li) =>
      li.textContent?.replace(/\s+/g, ' ').trim(),
    );
    expect(lines).toEqual(['500 g Wheat flour', 'to taste Salt', '100 g Nutella']);
    const brand = element.querySelectorAll('.ingredients li')[2].querySelector('span:last-child');
    expect((brand as HTMLElement).style.color).toBe('rgb(139, 58, 26)');
  });

  it('should leave out the ingredients section when there are none', async () => {
    http.expectOne('/api/recipes/7').flush({ ...RECIPE, ingredients: [] });
    await fixture.whenStable();

    expect(element.querySelector('.ingredients')).toBeNull();
  });

  it('should list the steps in order with their type and duration', async () => {
    http.expectOne('/api/recipes/7').flush(RECIPE);
    await fixture.whenStable();

    const steps = Array.from(element.querySelectorAll('.steps li'));
    expect(steps.length).toBe(2);
    expect(steps[0].textContent).toContain('Make the batter');
    expect(steps[0].textContent).toContain('No-heat preparation');
    expect(steps[0].textContent).toContain('Whisk the flour and the milk.');
    expect(steps[1].textContent).toContain('Step 2');
    expect(steps[1].textContent?.replace(/\s+/g, ' ')).toContain('Frying · 15 min');
  });

  it('should show the photos with their step', async () => {
    http.expectOne('/api/recipes/7').flush(RECIPE);
    await fixture.whenStable();

    const steps = Array.from(element.querySelectorAll('.steps li'));
    const first = Array.from(steps[0].querySelectorAll('img'));
    expect(first.map((img) => img.getAttribute('src'))).toEqual([
      '/api/images/a.png',
      '/api/images/b.png',
    ]);
    expect(first[0].alt).toBe('Photo 1 of step 1');
    expect(steps[1].querySelector('img')).toBeNull();
  });

  it('should show the story and the additional photos', async () => {
    http.expectOne('/api/recipes/7').flush(RECIPE);
    await fixture.whenStable();

    expect(element.querySelector('.story')?.textContent).toContain('My grandmother made it');
    const photos = Array.from(element.querySelectorAll('.more-photos img'));
    expect(photos.map((img) => img.getAttribute('src'))).toEqual([
      '/api/images/x.png',
      '/api/images/y.png',
    ]);
  });

  it('should leave out the story and the additional photos when there are none', async () => {
    http.expectOne('/api/recipes/7').flush({ ...RECIPE, story: null, photos: [] });
    await fixture.whenStable();

    expect(element.querySelector('.story')).toBeNull();
    expect(element.querySelector('.more-photos')).toBeNull();
    expect(element.textContent).not.toContain('Story');
  });

  it('should not show a preparation section for a recipe without steps', async () => {
    http.expectOne('/api/recipes/7').flush({ ...RECIPE, steps: [] });
    await fixture.whenStable();

    expect(element.querySelector('.steps')).toBeNull();
    expect(element.textContent).not.toContain('Preparation');
  });

  it('should highlight the allergens of the recipe', async () => {
    http.expectOne('/api/recipes/7').flush(RECIPE);
    await fixture.whenStable();

    const box = element.querySelector('.allergens');
    expect(box?.textContent).toContain('Contains:');
    expect(box?.textContent).toContain('Gluten, Milk');
  });

  it('should say when the ingredients bring no allergens', async () => {
    http.expectOne('/api/recipes/7').flush({ ...RECIPE, allergens: [] });
    await fixture.whenStable();

    expect(element.querySelector('.allergens')).toBeNull();
    expect(element.textContent).toContain('No known allergens');
  });

  it('should leave out the region when the author had none', async () => {
    http.expectOne('/api/recipes/7').flush({ ...RECIPE, region: null });
    await fixture.whenStable();

    expect(element.querySelector('.region')).toBeNull();
  });

  it('should say when the recipe does not exist', async () => {
    http.expectOne('/api/recipes/7').flush(null, { status: 404, statusText: 'Not Found' });
    await fixture.whenStable();

    expect(element.querySelector('[role="alert"]')?.textContent).toContain("doesn't exist");
  });

  it('should offer a retry when loading fails', async () => {
    http.expectOne('/api/recipes/7').flush(null, { status: 500, statusText: 'Error' });
    await fixture.whenStable();
    expect(element.querySelector('[role="alert"]')?.textContent).toContain("couldn't load");

    element.querySelector('button')!.click();
    http.expectOne('/api/recipes/7').flush(RECIPE);
  });
});
