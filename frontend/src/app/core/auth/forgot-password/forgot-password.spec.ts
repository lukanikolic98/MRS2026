import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { ForgotPassword } from './forgot-password';

describe('ForgotPassword', () => {
  let fixture: ComponentFixture<ForgotPassword>;
  let element: HTMLElement;
  let http: HttpTestingController;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    fixture = TestBed.createComponent(ForgotPassword);
    element = fixture.nativeElement as HTMLElement;
    http = TestBed.inject(HttpTestingController);
    await fixture.whenStable();
  });

  afterEach(() => http.verify());

  function submit(email: string) {
    const input = element.querySelector('input')!;
    input.value = email;
    input.dispatchEvent(new Event('input'));
    element.querySelector('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  }

  it('should not send an invalid email', () => {
    submit('not-an-email');

    http.expectNone('/api/auth/forgot-password');
    expect(element.querySelector('mat-error')).not.toBeNull();
  });

  it('should say the same thing for any address', () => {
    submit('nobody@example.com');
    http
      .expectOne('/api/auth/forgot-password')
      .flush(null, { status: 204, statusText: 'No Content' });
    fixture.detectChanges();

    expect(element.textContent).toContain("If an account exists for that email, we've sent");
    expect(element.querySelector('a[href="/login"]')).not.toBeNull();
  });

  it('should send the email as typed', () => {
    submit('chef@example.com');

    const request = http.expectOne('/api/auth/forgot-password');
    expect(request.request.body).toEqual({ email: 'chef@example.com' });
    request.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('should ask to try again when the request fails', () => {
    submit('chef@example.com');
    http.expectOne('/api/auth/forgot-password').flush(null, { status: 500, statusText: 'Error' });
    fixture.detectChanges();

    expect(element.querySelector('[role="alert"]')?.textContent).toContain('try again');
  });
});
