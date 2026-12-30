import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { onePage } from '../recipes/page.testing';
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
    http
      .expectOne('/api/favorites?page=1')
      .flush(onePage([recipe(4, 'Pancakes'), recipe(3, 'Bread', 5400)]));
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
    http.expectOne('/api/favorites?page=1').flush(onePage([]));
    await fixture.whenStable();

    expect(element.textContent).toContain("You haven't marked any favorites yet");
    expect(element.querySelector('a[href="/recipes"]')).not.toBeNull();
  });

  it('should offer to try again when loading fails', async () => {
    http.expectOne('/api/favorites?page=1').flush(null, { status: 500, statusText: 'Error' });
    await fixture.whenStable();
    expect(element.querySelector('[role="alert"]')?.textContent).toContain(
      "We couldn't load your favorites",
    );

    element.querySelector<HTMLButtonElement>('button')!.click();
    http.expectOne('/api/favorites?page=1').flush(onePage([recipe(4, 'Pancakes')]));
    await fixture.whenStable();

    expect(element.querySelectorAll('li').length).toBe(1);
  });

  it('should show one page and go to the next and the previous page', async () => {
    http.expectOne('/api/favorites?page=1').flush({
      items: [recipe(4, 'Pancakes')],
      page: 1,
      totalPages: 2,
      totalItems: 11,
    });
    await fixture.whenStable();
    expect(element.querySelector('.current')?.textContent).toBe('Page 1 of 2');

    element.querySelector<HTMLButtonElement>('button[aria-label="Next page"]')!.click();
    http.expectOne('/api/favorites?page=2').flush({
      items: [recipe(3, 'Bread')],
      page: 2,
      totalPages: 2,
      totalItems: 11,
    });
    await fixture.whenStable();
    expect(element.querySelector('.title')?.textContent).toBe('Bread');
    expect(element.querySelector('.current')?.textContent).toBe('Page 2 of 2');

    element.querySelector<HTMLButtonElement>('button[aria-label="Previous page"]')!.click();
    http.expectOne('/api/favorites?page=1').flush({
      items: [recipe(4, 'Pancakes')],
      page: 1,
      totalPages: 2,
      totalItems: 11,
    });
    await fixture.whenStable();
    expect(element.querySelector('.title')?.textContent).toBe('Pancakes');
  });

  it('should show no page controls for a short list', async () => {
    http.expectOne('/api/favorites?page=1').flush(onePage([recipe(4, 'Pancakes')]));
    await fixture.whenStable();

    expect(element.querySelector('app-pager nav')).toBeNull();
  });
});
