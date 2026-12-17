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
  createdAt: '2026-12-17T10:00:00Z',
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
