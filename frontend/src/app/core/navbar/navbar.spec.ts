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

  describe('Admin entry', () => {
    const links = async (role: string) => {
      TestBed.configureTestingModule({
        providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
      });
      const fixture = TestBed.createComponent(Navbar);
      TestBed.inject(AuthService).restoreSession().subscribe();
      TestBed.inject(HttpTestingController)
        .expectOne('/api/auth/me')
        .flush({ id: 1, username: 'someone', email: 'someone@example.com', role });
      await fixture.whenStable();
      const anchors = (fixture.nativeElement as HTMLElement).querySelectorAll('nav a');
      return Array.from(anchors, (link) => link.getAttribute('href'));
    };

    it('should be shown to an administrator', async () => {
      expect(await links('ROLE_ADMIN')).toContain('/admin');
    });

    it('should be hidden from a regular user', async () => {
      expect(await links('ROLE_USER')).not.toContain('/admin');
    });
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
