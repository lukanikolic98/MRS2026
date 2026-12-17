import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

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
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    fixture = TestBed.createComponent(Profile);
    element = fixture.nativeElement as HTMLElement;
    http = TestBed.inject(HttpTestingController);
    await fixture.whenStable();
  });

  afterEach(() => http.verify());

  async function show(body: object) {
    http.expectOne('/api/profile/me').flush(body);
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

  it('should offer to try again when the profile cannot be loaded', async () => {
    http.expectOne('/api/profile/me').flush(null, { status: 500, statusText: 'Error' });
    await fixture.whenStable();
    expect(element.querySelector('[role="alert"]')).not.toBeNull();

    element.querySelector('button')!.click();
    await show(FULL);

    expect(element.querySelector('h2')?.textContent).toBe('chef');
  });
});
