import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { AuthService } from '../auth/auth.service';
import { Navbar } from './navbar';

describe('Navbar', () => {
  it('should offer log in and sign up, then the user and log out', async () => {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(Navbar);
    await fixture.whenStable();
    const account = () => (fixture.nativeElement as HTMLElement).querySelector('.account')!;
    expect(account().textContent).toContain('Log in');
    expect(account().textContent).toContain('Sign up');

    TestBed.inject(AuthService).restoreSession().subscribe();
    TestBed.inject(HttpTestingController)
      .expectOne('/api/auth/me')
      .flush({ id: 1, username: 'chef', email: 'chef@example.com', role: 'ROLE_USER' });
    await fixture.whenStable();

    expect(account().textContent).toContain('chef');
    expect(account().textContent).toContain('Log out');
    expect(account().textContent).not.toContain('Sign up');
  });

  it('should link to the four main pages', async () => {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(Navbar);
    await fixture.whenStable();
    const links = (fixture.nativeElement as HTMLElement).querySelectorAll('nav a');

    expect(Array.from(links, (link) => link.getAttribute('href'))).toEqual([
      '/',
      '/recipes',
      '/favorites',
      '/profile',
    ]);
  });
});
