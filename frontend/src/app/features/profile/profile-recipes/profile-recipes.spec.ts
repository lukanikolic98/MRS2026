import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { RecipeSummary } from '../../recipes/recipe.service';
import { ProfileRecipes } from './profile-recipes';

const recipe = (id: number, title: string, seconds = 5400): RecipeSummary => ({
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

describe('ProfileRecipes', () => {
  let fixture: ComponentFixture<ProfileRecipes>;
  let element: HTMLElement;
  let http: HttpTestingController;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    fixture = TestBed.createComponent(ProfileRecipes);
    fixture.componentRef.setInput('username', 'chef');
    element = fixture.nativeElement as HTMLElement;
    http = TestBed.inject(HttpTestingController);
    await fixture.whenStable();
  });

  afterEach(() => http.verify());

  async function show(body: RecipeSummary[]) {
    http.expectOne('/api/profile/chef/recipes').flush(body);
    await fixture.whenStable();
  }

  it('should show the basic information of each recipe and link to its page', async () => {
    await show([recipe(4, 'Pancakes'), recipe(3, 'Bread', 600)]);

    const items = Array.from(element.querySelectorAll<HTMLAnchorElement>('.recipe'));
    expect(items.map((a) => a.getAttribute('href'))).toEqual(['/recipes/4', '/recipes/3']);
    expect(items[0].querySelector('img')?.getAttribute('src')).toBe('/api/images/4.png');
    expect(items[0].querySelector('.title')?.textContent).toBe('Pancakes');
    expect(items[0].textContent).toContain('Breakfast · Pancakes');
    expect(items[0].textContent).toContain('1 h 30 min');
    expect(items[0].textContent).toContain('4');
    expect(items[1].textContent).toContain('10 min');
  });

  it('should say that another user has no recipes', async () => {
    await show([]);

    expect(element.querySelector('.recipe')).toBeNull();
    expect(element.textContent).toContain("chef hasn't published any recipes yet.");
  });

  it('should say that I have no recipes', async () => {
    fixture.componentRef.setInput('own', true);
    await show([]);

    expect(element.textContent).toContain("You haven't published any recipes yet.");
  });

  it('should offer to try again when the recipes cannot be loaded', async () => {
    http.expectOne('/api/profile/chef/recipes').flush(null, { status: 500, statusText: 'Error' });
    await fixture.whenStable();
    expect(element.querySelector('[role="alert"]')?.textContent).toContain("couldn't load");

    element.querySelector('button')!.click();
    await show([recipe(4, 'Pancakes')]);

    expect(element.querySelectorAll('.recipe').length).toBe(1);
  });

  it('should load the recipes of another user when the name changes', async () => {
    await show([recipe(4, 'Pancakes')]);

    fixture.componentRef.setInput('username', 'baker');
    await fixture.whenStable();
    http.expectOne('/api/profile/baker/recipes').flush([]);
    await fixture.whenStable();

    expect(element.querySelector('.recipe')).toBeNull();
  });
});
