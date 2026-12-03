import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { Register } from './register';

describe('Register', () => {
  let fixture: ComponentFixture<Register>;
  let element: HTMLElement;
  let http: HttpTestingController;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    fixture = TestBed.createComponent(Register);
    element = fixture.nativeElement as HTMLElement;
    http = TestBed.inject(HttpTestingController);
    await fixture.whenStable();
  });

  afterEach(() => http.verify());

  async function submit(...values: string[]) {
    element.querySelectorAll('input').forEach((input, index) => {
      input.value = values[index];
      input.dispatchEvent(new Event('input'));
    });
    element.querySelector('form')!.dispatchEvent(new Event('submit'));
    await settle();
  }

  async function settle() {
    await new Promise((resolve) => setTimeout(resolve));
    fixture.detectChanges();
  }

  it('should not send a form with mismatched passwords', async () => {
    await submit('chef', 'chef@example.com', 'secret123', 'secret124');

    http.expectNone('/api/auth/register');
    expect(element.textContent).toContain('Passwords do not match');
  });

  it('should show every required message for an empty form', async () => {
    await submit('', '', '', '');

    http.expectNone('/api/auth/register');
    expect(element.querySelectorAll('mat-error').length).toBe(4);
  });

  it('should register and report that activation is pending', async () => {
    await submit('chef', 'chef@example.com', 'secret123', 'secret123');

    const request = http.expectOne('/api/auth/register');
    expect(request.request.body).toEqual({
      username: 'chef',
      email: 'chef@example.com',
      password: 'secret123',
      confirmPassword: 'secret123',
    });
    request.flush({ id: 1, username: 'chef', email: 'chef@example.com', role: 'ROLE_USER' });
    await settle();

    expect(element.textContent).toContain('activation link to chef@example.com');
  });

  it('should explain when the activation email could not be sent', async () => {
    await submit('chef', 'chef@example.com', 'secret123', 'secret123');

    http
      .expectOne('/api/auth/register')
      .flush(
        { errors: { form: 'We could not send the activation email.' } },
        { status: 503, statusText: 'Service Unavailable' },
      );
    await settle();

    expect(element.querySelector('[role="alert"]')?.textContent).toContain('activation email');
  });

  it('should show a taken username under its field', async () => {
    await submit('chef', 'chef@example.com', 'secret123', 'secret123');

    http
      .expectOne('/api/auth/register')
      .flush(
        { errors: { username: 'Username is already taken' } },
        { status: 409, statusText: 'Conflict' },
      );
    await settle();

    expect(element.querySelector('mat-error')?.textContent).toContain('Username is already taken');
  });
});
