import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, UrlTree, provideRouter } from '@angular/router';

import { adminGuard, authGuard, guestGuard } from './auth.guards';
import { AuthService } from './auth.service';

describe('auth guards', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
  });

  function run(guard: typeof authGuard) {
    const result = TestBed.runInInjectionContext(() =>
      guard({} as never, { url: '/profile' } as never),
    );
    return result instanceof UrlTree ? TestBed.inject(Router).serializeUrl(result) : result;
  }

  function logIn(role = 'ROLE_USER') {
    TestBed.inject(AuthService).login({ login: 'chef', password: 'secret123' }).subscribe();
    TestBed.inject(HttpTestingController)
      .expectOne('/api/auth/login')
      .flush({ id: 1, username: 'chef', role });
  }

  it('should send a visitor to log in, remembering the page', () => {
    expect(run(authGuard)).toBe('/login?returnUrl=%2Fprofile');
    expect(run(guestGuard)).toBe(true);
  });

  it('should let a user in, and keep them off the log in page', () => {
    logIn();

    expect(run(authGuard)).toBe(true);
    expect(run(guestGuard)).toBe('/');
  });

  it('should keep everyone but administrators out of the admin pages', () => {
    expect(run(adminGuard)).toBe('/login?returnUrl=%2Fprofile');
  });

  it('should send a regular user home from the admin pages', () => {
    logIn('ROLE_USER');

    expect(run(adminGuard)).toBe('/');
  });

  it('should let an administrator into the admin pages', () => {
    logIn('ROLE_ADMIN');

    expect(run(adminGuard)).toBe(true);
  });
});
