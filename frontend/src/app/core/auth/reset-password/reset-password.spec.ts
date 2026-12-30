import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { ResetPassword } from './reset-password';

describe('ResetPassword', () => {
  let fixture: ComponentFixture<ResetPassword>;
  let element: HTMLElement;
  let http: HttpTestingController;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    fixture = TestBed.createComponent(ResetPassword);
    element = fixture.nativeElement as HTMLElement;
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  async function open(token?: string) {
    fixture.componentRef.setInput('token', token);
    await fixture.whenStable();
  }

  function submit(...values: string[]) {
    element.querySelectorAll('input').forEach((input, index) => {
      input.value = values[index];
      input.dispatchEvent(new Event('input'));
    });
    element.querySelector('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  }

  it('should explain a link without a token', async () => {
    await open();

    expect(element.textContent).toContain("This link doesn't work");
    expect(element.querySelector('a[href="/forgot-password"]')).not.toBeNull();
  });

  it('should not send a weak password', async () => {
    await open('abc');
    submit('short', 'short');

    http.expectNone('/api/auth/reset-password');
    expect(element.textContent).toContain('Use at least 8 characters');
  });

  it('should not send passwords that differ', async () => {
    await open('abc');
    submit('newsecret456', 'newsecret457');

    http.expectNone('/api/auth/reset-password');
    expect(element.textContent).toContain('Passwords do not match');
  });

  it('should change the password and offer to log in', async () => {
    await open('abc');
    submit('newsecret456', 'newsecret456');

    const request = http.expectOne('/api/auth/reset-password');
    expect(request.request.body).toEqual({
      token: 'abc',
      password: 'newsecret456',
      confirmPassword: 'newsecret456',
    });
    request.flush(null, { status: 204, statusText: 'No Content' });
    fixture.detectChanges();

    expect(element.textContent).toContain('Password changed');
    expect(element.querySelector('a[href="/login"]')).not.toBeNull();
  });

  it('should show that the link has stopped working when the server refuses it', async () => {
    await open('abc');
    submit('newsecret456', 'newsecret456');

    http
      .expectOne('/api/auth/reset-password')
      .flush(
        { errors: { token: 'This reset link is invalid, expired or already used' } },
        { status: 400, statusText: 'Bad Request' },
      );
    fixture.detectChanges();

    expect(element.textContent).toContain("This link doesn't work");
  });
});
