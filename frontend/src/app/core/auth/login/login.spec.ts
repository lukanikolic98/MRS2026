import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';

import { AuthService } from '../auth.service';
import { Login } from './login';

describe('Login', () => {
  let fixture: ComponentFixture<Login>;
  let element: HTMLElement;
  let http: HttpTestingController;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    fixture = TestBed.createComponent(Login);
    element = fixture.nativeElement as HTMLElement;
    http = TestBed.inject(HttpTestingController);
    await fixture.whenStable();
  });

  afterEach(() => http.verify());

  function submit(...values: string[]) {
    element.querySelectorAll('input').forEach((input, index) => {
      input.value = values[index];
      input.dispatchEvent(new Event('input'));
    });
    element.querySelector('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  }

  it('should link to the forgotten password page', () => {
    expect(element.querySelector('a[href="/forgot-password"]')).not.toBeNull();
  });

  it('should not send an empty form', () => {
    submit('', '');

    http.expectNone('/api/auth/login');
    expect(element.querySelectorAll('mat-error').length).toBe(2);
  });

  it('should open the home page after logging in', () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);

    submit('chef', 'secret123');
    const request = http.expectOne('/api/auth/login');
    expect(request.request.body).toEqual({ login: 'chef', password: 'secret123' });
    request.flush({ id: 1, username: 'chef', email: 'chef@example.com', role: 'ROLE_USER' });

    expect(navigate).toHaveBeenCalledWith('/');
    expect(TestBed.inject(AuthService).currentUser()?.username).toBe('chef');
  });

  for (const [returnUrl, destination] of [
    ['/profile', '/profile'],
    ['//evil.example', '/'],
    ['https://evil.example', '/'],
  ]) {
    it(`should go to ${destination} when asked to return to ${returnUrl}`, () => {
      const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
      fixture.componentRef.setInput('returnUrl', returnUrl);

      submit('chef', 'secret123');
      http.expectOne('/api/auth/login').flush({ id: 1, username: 'chef' });

      expect(navigate).toHaveBeenCalledWith(destination);
    });
  }

  it('should show the error for the whole form, not for one field', () => {
    submit('chef', 'wrong');

    http
      .expectOne('/api/auth/login')
      .flush(
        { errors: { form: 'Incorrect username, email or password' } },
        { status: 401, statusText: 'Unauthorized' },
      );
    fixture.detectChanges();

    expect(element.querySelector('[role="alert"]')?.textContent).toContain(
      'Incorrect username, email or password',
    );
    expect(element.querySelector('mat-error')).toBeNull();
  });
});
