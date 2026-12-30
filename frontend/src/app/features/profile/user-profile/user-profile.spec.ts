import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';

import { AuthService } from '../../../core/auth/auth.service';
import { onePage } from '../../recipes/page.testing';
import { UserProfile } from './user-profile';

const BAKER = {
  username: 'baker',
  profileImage: '/api/images/b.png',
  region: 'Paris',
  biography: 'Bread.',
  publishedRecipes: 2,
};

describe('UserProfile', () => {
  let fixture: ComponentFixture<UserProfile>;
  let element: HTMLElement;
  let http: HttpTestingController;

  async function open(username: string, me = 'chef') {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([{ path: 'profile', component: UserProfile }]),
      ],
    });
    vi.spyOn(TestBed.inject(AuthService), 'currentUser').mockReturnValue({
      id: 1,
      username: me,
      email: 'x@example.com',
      role: 'ROLE_USER',
    });
    fixture = TestBed.createComponent(UserProfile);
    fixture.componentRef.setInput('username', username);
    element = fixture.nativeElement as HTMLElement;
    http = TestBed.inject(HttpTestingController);
    await fixture.whenStable();
  }

  afterEach(() => http.verify());

  it('should show the public data without any edit controls', async () => {
    await open('baker');
    http.expectOne('/api/profile/baker').flush(BAKER);
    await fixture.whenStable();
    http.expectOne('/api/profile/baker/recipes?page=1').flush(onePage([]));
    await fixture.whenStable();

    expect(element.querySelector('h2')?.textContent).toBe('baker');
    expect(element.querySelector('img.avatar')?.getAttribute('src')).toBe('/api/images/b.png');
    expect(element.textContent).toContain('Paris');
    expect(element.textContent).toContain('Bread.');
    expect(element.querySelector('button, input, textarea')).toBeNull();
    // The favorites are private, so another user's profile has no link to them.
    expect(element.querySelector('a[href="/favorites"]')).toBeNull();
  });

  it("should say that the user hasn't published any recipes", async () => {
    await open('baker');
    http.expectOne('/api/profile/baker').flush(BAKER);
    await fixture.whenStable();
    http.expectOne('/api/profile/baker/recipes?page=1').flush(onePage([]));
    await fixture.whenStable();

    expect(element.textContent).toContain("baker hasn't published any recipes yet.");
  });

  it('should say when the user does not exist', async () => {
    await open('nobody');
    http.expectOne('/api/profile/nobody').flush(null, { status: 404, statusText: 'Not Found' });
    await fixture.whenStable();

    expect(element.querySelector('[role="alert"]')?.textContent).toContain('no user');
  });

  it('should offer a retry when loading fails', async () => {
    await open('baker');
    http.expectOne('/api/profile/baker').flush(null, { status: 500, statusText: 'Error' });
    await fixture.whenStable();
    expect(element.querySelector('[role="alert"]')?.textContent).toContain("couldn't load");

    element.querySelector('button')!.click();
    http.expectOne('/api/profile/baker').flush(BAKER);
  });

  it('should send a user to their own editable profile', async () => {
    await open('Chef');
    await fixture.whenStable();

    expect(TestBed.inject(Router).url).toBe('/profile');
    http.expectNone('/api/profile/Chef');
  });
});
