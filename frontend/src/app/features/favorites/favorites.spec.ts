import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { RecipeSummary } from '../recipes/recipe.service';
import { Favorites } from './favorites';

const recipe = (id: number, title: string, seconds = 1800): RecipeSummary => ({
  id,
  title,
  mealType: { id: 1, name: 'Breakfast' },
  dishType: { id: 2, name: 'Pancakes' },
  dietTypes: [{ id: 3, name: 'Vegetarian' }],
  servings: 4,
  totalTimeSeconds: seconds,
  mainPhoto: `/api/images/${id}.png`,
  createdAt: '2026-12-17T10:00:00Z',
});

describe('Favorites', () => {
  let fixture: ComponentFixture<Favorites>;
  let element: HTMLElement;
  let http: HttpTestingController;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    fixture = TestBed.createComponent(Favorites);
    element = fixture.nativeElement as HTMLElement;
    http = TestBed.inject(HttpTestingController);
    await fixture.whenStable();
  });

  afterEach(() => http.verify());

  it('should list my favorites in the order the server gives and open them', async () => {
    expect(element.querySelector('mat-spinner')).not.toBeNull();
    http.expectOne('/api/favorites').flush([recipe(4, 'Pancakes'), recipe(3, 'Bread', 5400)]);
    await fixture.whenStable();

    const items = element.querySelectorAll('li');
    expect(Array.from(items, (li) => li.querySelector('.title')?.textContent)).toEqual([
      'Pancakes',
      'Bread',
    ]);
    expect(items[0].querySelector('a')?.getAttribute('href')).toBe('/recipes/4');
    expect(items[0].textContent).toContain('Breakfast · Pancakes');
    expect(items[1].textContent).toContain('1 h 30 min');
  });

  it('should say so when there are no favorites yet', async () => {
    http.expectOne('/api/favorites').flush([]);
    await fixture.whenStable();

    expect(element.textContent).toContain("You haven't marked any favorites yet");
    expect(element.querySelector('a[href="/recipes"]')).not.toBeNull();
  });

  it('should offer to try again when loading fails', async () => {
    http.expectOne('/api/favorites').flush(null, { status: 500, statusText: 'Error' });
    await fixture.whenStable();
    expect(element.querySelector('[role="alert"]')?.textContent).toContain(
      "We couldn't load your favorites",
    );

    element.querySelector<HTMLButtonElement>('button')!.click();
    http.expectOne('/api/favorites').flush([recipe(4, 'Pancakes')]);
    await fixture.whenStable();

    expect(element.querySelectorAll('li').length).toBe(1);
  });
});
