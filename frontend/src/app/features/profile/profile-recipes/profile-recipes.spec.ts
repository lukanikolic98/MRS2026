import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MatDialog } from '@angular/material/dialog';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';

import { RecipeSummary } from '../../recipes/recipe.service';
import { onePage } from '../../recipes/page.testing';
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
    http.expectOne('/api/profile/chef/recipes?page=1').flush(onePage(body));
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

  it('should offer to add a recipe and show edit and delete on my own recipes', async () => {
    fixture.componentRef.setInput('own', true);
    await show([recipe(4, 'Pancakes'), recipe(3, 'Bread')]);

    expect(element.querySelector('a[href="/recipes/new"]')?.textContent).toContain('Add recipe');
    const actions = Array.from(element.querySelectorAll('.actions a, .actions button'));
    expect(actions.map((b) => b.getAttribute('aria-label'))).toEqual([
      'Edit Pancakes',
      'Delete Pancakes',
      'Edit Bread',
      'Delete Bread',
    ]);
    expect(element.querySelector('a[aria-label="Edit Pancakes"]')?.getAttribute('href')).toBe(
      '/recipes/4/edit',
    );
    expect(element.querySelector('a[aria-label="Edit Bread"]')?.getAttribute('href')).toBe(
      '/recipes/3/edit',
    );
  });

  const answer = (confirmed: boolean | undefined) =>
    vi.spyOn(TestBed.inject(MatDialog), 'open').mockReturnValue({
      afterClosed: () => of(confirmed),
    } as never);

  const deleteButton = (title: string) =>
    element.querySelector<HTMLButtonElement>(`button[aria-label="Delete ${title}"]`)!;

  it('should delete a recipe after the author confirms and tell the page', async () => {
    fixture.componentRef.setInput('own', true);
    const deleted: number[] = [];
    fixture.componentInstance.deleted.subscribe((id) => deleted.push(id));
    await show([recipe(4, 'Pancakes'), recipe(3, 'Bread')]);
    const dialog = answer(true);

    deleteButton('Pancakes').click();
    expect(dialog).toHaveBeenCalledWith(expect.anything(), { data: { title: 'Pancakes' } });
    http.expectOne({ method: 'DELETE', url: '/api/recipes/4' }).flush(null, {
      status: 204,
      statusText: 'No Content',
    });
    await fixture.whenStable();
    // The page is loaded again, so it stays full and the count is right.
    http.expectOne('/api/profile/chef/recipes?page=1').flush(onePage([recipe(3, 'Bread')]));
    await fixture.whenStable();

    expect(Array.from(element.querySelectorAll('.title'), (t) => t.textContent)).toEqual(['Bread']);
    expect(deleted).toEqual([4]);
  });

  const pageOf = (page: number, items: RecipeSummary[]) => ({
    items,
    page,
    totalPages: 2,
    totalItems: 11,
  });

  it('should show one page and go to the next and the previous page', async () => {
    http.expectOne('/api/profile/chef/recipes?page=1').flush(pageOf(1, [recipe(4, 'Pancakes')]));
    await fixture.whenStable();
    expect(element.querySelector('.current')?.textContent).toBe('Page 1 of 2');

    element.querySelector<HTMLButtonElement>('button[aria-label="Next page"]')!.click();
    http.expectOne('/api/profile/chef/recipes?page=2').flush(pageOf(2, [recipe(3, 'Bread')]));
    await fixture.whenStable();
    expect(element.querySelector('.title')?.textContent).toBe('Bread');
    expect(element.querySelector('.current')?.textContent).toBe('Page 2 of 2');

    element.querySelector<HTMLButtonElement>('button[aria-label="Previous page"]')!.click();
    http.expectOne('/api/profile/chef/recipes?page=1').flush(pageOf(1, [recipe(4, 'Pancakes')]));
    await fixture.whenStable();
    expect(element.querySelector('.title')?.textContent).toBe('Pancakes');
  });

  it('should show no page controls for a short list', async () => {
    await show([recipe(4, 'Pancakes')]);

    expect(element.querySelector('app-pager nav')).toBeNull();
  });

  it('should stay on the same page after a delete, or step back when the page is gone', async () => {
    fixture.componentRef.setInput('own', true);
    http.expectOne('/api/profile/chef/recipes?page=1').flush(pageOf(1, [recipe(4, 'Pancakes')]));
    await fixture.whenStable();
    element.querySelector<HTMLButtonElement>('button[aria-label="Next page"]')!.click();
    http.expectOne('/api/profile/chef/recipes?page=2').flush(pageOf(2, [recipe(3, 'Bread')]));
    await fixture.whenStable();
    answer(true);

    deleteButton('Bread').click();
    http.expectOne('/api/recipes/3').flush(null, { status: 204, statusText: 'No Content' });
    await fixture.whenStable();
    // That was the only recipe on page 2, so the server answers with the last page that is left.
    http
      .expectOne('/api/profile/chef/recipes?page=2')
      .flush({ items: [recipe(4, 'Pancakes')], page: 1, totalPages: 1, totalItems: 1 });
    await fixture.whenStable();

    expect(element.querySelector('.title')?.textContent).toBe('Pancakes');
    expect(element.querySelector('app-pager nav')).toBeNull();
  });

  it('should keep the recipe when the author cancels', async () => {
    fixture.componentRef.setInput('own', true);
    await show([recipe(4, 'Pancakes')]);
    answer(false);

    deleteButton('Pancakes').click();
    await fixture.whenStable();

    http.expectNone('/api/recipes/4');
    expect(element.querySelectorAll('.recipe').length).toBe(1);
  });

  it('should keep the recipe and say so when it cannot be deleted', async () => {
    fixture.componentRef.setInput('own', true);
    await show([recipe(4, 'Pancakes')]);
    answer(true);

    deleteButton('Pancakes').click();
    http.expectOne('/api/recipes/4').flush(null, { status: 500, statusText: 'Error' });
    await fixture.whenStable();

    expect(element.querySelectorAll('.recipe').length).toBe(1);
    expect(element.querySelector('[role="alert"]')?.textContent).toContain(
      "We couldn't delete Pancakes",
    );
    expect(deleteButton('Pancakes').disabled).toBe(false);
  });

  it('should treat a recipe that is already gone as deleted', async () => {
    fixture.componentRef.setInput('own', true);
    await show([recipe(4, 'Pancakes')]);
    answer(true);

    deleteButton('Pancakes').click();
    http.expectOne('/api/recipes/4').flush(null, { status: 404, statusText: 'Not Found' });
    await fixture.whenStable();
    http.expectOne('/api/profile/chef/recipes?page=1').flush(onePage([]));
    await fixture.whenStable();

    expect(element.querySelector('.recipe')).toBeNull();
    expect(element.querySelector('[role="alert"]')).toBeNull();
  });

  it('should offer to add a recipe even when I have none', async () => {
    fixture.componentRef.setInput('own', true);
    await show([]);

    expect(element.querySelector('a[href="/recipes/new"]')).not.toBeNull();
  });

  it("should not show add, edit or delete on another user's recipes", async () => {
    await show([recipe(4, 'Pancakes')]);

    expect(element.querySelector('a[href="/recipes/new"]')).toBeNull();
    expect(element.querySelector('.actions')).toBeNull();
    expect(element.querySelector('button')).toBeNull();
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
    http
      .expectOne('/api/profile/chef/recipes?page=1')
      .flush(null, { status: 500, statusText: 'Error' });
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
    http.expectOne('/api/profile/baker/recipes?page=1').flush(onePage([]));
    await fixture.whenStable();

    expect(element.querySelector('.recipe')).toBeNull();
  });
});
