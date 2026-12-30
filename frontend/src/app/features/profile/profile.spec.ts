import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MatDialog } from '@angular/material/dialog';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';

import { onePage } from '../recipes/page.testing';
import { Profile } from './profile';

const FULL = {
  username: 'chef',
  profileImage: '/images/chef.png',
  region: 'Belgrade',
  biography: 'I cook with what is in the fridge.',
  publishedRecipes: 3,
};

describe('Profile', () => {
  let fixture: ComponentFixture<Profile>;
  let element: HTMLElement;
  let http: HttpTestingController;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    fixture = TestBed.createComponent(Profile);
    element = fixture.nativeElement as HTMLElement;
    http = TestBed.inject(HttpTestingController);
    await fixture.whenStable();
  });

  afterEach(() => http.verify());

  async function show(body: object, recipes: object[] = []) {
    http.expectOne('/api/profile/me').flush(body);
    await fixture.whenStable();
    http.expectOne('/api/profile/chef/recipes?page=1').flush(onePage(recipes));
    await fixture.whenStable();
  }

  it('should show everything about a user with a full profile', async () => {
    await show(FULL);

    expect(element.querySelector('h2')?.textContent).toBe('chef');
    expect(element.querySelector('img.avatar')?.getAttribute('src')).toBe('/images/chef.png');
    expect(element.textContent).toContain('Belgrade');
    expect(element.textContent).toContain('I cook with what is in the fridge.');
    expect(element.textContent).toContain('Location');
    expect(element.textContent).toContain('Biography');
    expect(element.textContent).toContain('Published recipes');
    expect(element.querySelector('dl')?.textContent).toContain('3');
  });

  it('should show the default image and mark empty fields as not set for a new account', async () => {
    await show({ ...FULL, profileImage: null, region: null, biography: null, publishedRecipes: 0 });

    expect(element.querySelector('img.avatar')).toBeNull();
    expect(element.querySelector('mat-icon.default')).not.toBeNull();
    const rows = Array.from(element.querySelectorAll('.row'), (row) => row.textContent);
    expect(rows[0]).toContain('Location');
    expect(rows[0]).toContain('Not set');
    expect(rows[1]).toContain('Biography');
    expect(rows[1]).toContain('Not set');
    expect(rows[2]).toContain('0');
  });

  it('should list my published recipes, or say that there are none', async () => {
    await show(FULL, [
      {
        id: 4,
        title: 'Pancakes',
        mealType: { id: 1, name: 'Breakfast' },
        dishType: { id: 2, name: 'Pancakes' },
        dietTypes: [],
        servings: 4,
        totalTimeSeconds: 1800,
        mainPhoto: '/api/images/p.png',
        createdAt: '2026-12-17T10:00:00Z',
      },
    ]);
    expect(element.querySelector('.recipe')?.getAttribute('href')).toBe('/recipes/4');
    expect(element.textContent).toContain('Pancakes');
  });

  it('should say I have no recipes yet when there are none', async () => {
    await show(FULL);

    expect(element.querySelector('.recipe')).toBeNull();
    expect(element.textContent).toContain("You haven't published any recipes yet.");
  });

  const button = (text: string) =>
    Array.from(element.querySelectorAll('button')).find((b) => b.textContent?.includes(text))!;

  it('should link my profile to my favorites', async () => {
    await show(FULL);

    expect(element.querySelector('a[href="/favorites"]')?.textContent).toContain('My favorites');
  });

  it('should show the change password form in place of the recipes and go back', async () => {
    await show(FULL);
    expect(element.querySelector('app-change-password')).toBeNull();

    button('Change password').click();
    await fixture.whenStable();
    expect(element.querySelector('app-change-password')).not.toBeNull();
    expect(element.querySelector('app-profile-recipes')).toBeNull();
    // The profile stays on the left.
    expect(element.querySelector('aside')?.textContent).toContain('Belgrade');

    button('Back to recipes').click();
    await fixture.whenStable();
    http.expectOne('/api/profile/chef/recipes?page=1').flush(onePage([]));
    await fixture.whenStable();

    expect(element.querySelector('app-change-password')).toBeNull();
    expect(element.querySelector('app-profile-recipes')).not.toBeNull();
  });

  it('should show one recipe less in the profile after a recipe is deleted', async () => {
    const pancakes = {
      id: 4,
      title: 'Pancakes',
      mealType: { id: 1, name: 'Breakfast' },
      dishType: { id: 2, name: 'Pancakes' },
      dietTypes: [],
      servings: 4,
      totalTimeSeconds: 1800,
      mainPhoto: '/api/images/p.png',
      createdAt: '2026-12-17T10:00:00Z',
    };
    await show(FULL, [pancakes]);
    expect(element.querySelector('dl')?.textContent).toContain('3');
    vi.spyOn(TestBed.inject(MatDialog), 'open').mockReturnValue({
      afterClosed: () => of(true),
    } as never);

    element.querySelector<HTMLButtonElement>('button[aria-label="Delete Pancakes"]')!.click();
    http.expectOne('/api/recipes/4').flush(null, { status: 204, statusText: 'No Content' });
    await fixture.whenStable();
    http.expectOne('/api/profile/chef/recipes?page=1').flush(onePage([]));
    await fixture.whenStable();

    expect(element.querySelector('dl')?.textContent).toContain('2');
    expect(element.querySelector('dl')?.textContent).not.toContain('3');
    expect(element.querySelector('.recipe')).toBeNull();
  });

  it('should keep the profile on the left and the recipes in the middle', async () => {
    await show(FULL);

    expect(element.querySelector('aside h2')?.textContent).toBe('chef');
    expect(element.querySelector('aside app-profile-recipes')).toBeNull();
    expect(element.querySelector('section app-profile-recipes')).not.toBeNull();
  });

  it('should offer to try again when the profile cannot be loaded', async () => {
    http.expectOne('/api/profile/me').flush(null, { status: 500, statusText: 'Error' });
    await fixture.whenStable();
    expect(element.querySelector('[role="alert"]')).not.toBeNull();

    element.querySelector('button')!.click();
    await show(FULL);

    expect(element.querySelector('h2')?.textContent).toBe('chef');
  });
});
