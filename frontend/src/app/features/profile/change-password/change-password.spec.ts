import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { ChangePassword } from './change-password';

describe('ChangePassword', () => {
  let fixture: ComponentFixture<ChangePassword>;
  let element: HTMLElement;
  let http: HttpTestingController;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    fixture = TestBed.createComponent(ChangePassword);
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
    await fixture.whenStable();
  }

  it('should not send an empty form', async () => {
    await submit('', '', '');

    http.expectNone('/api/auth/change-password');
    expect(element.querySelectorAll('mat-error').length).toBe(3);
  });

  it('should not send a weak new password', async () => {
    await submit('secret123', 'short', 'short');

    http.expectNone('/api/auth/change-password');
    expect(element.textContent).toContain('Use at least 8 characters');
  });

  it('should not send new passwords that differ', async () => {
    await submit('secret123', 'newsecret456', 'newsecret457');

    http.expectNone('/api/auth/change-password');
    expect(element.textContent).toContain('Passwords do not match');
  });

  it('should show a wrong current password under that field', async () => {
    await submit('wrongpass1', 'newsecret456', 'newsecret456');

    http
      .expectOne('/api/auth/change-password')
      .flush(
        { errors: { currentPassword: 'Current password is incorrect' } },
        { status: 400, statusText: 'Bad Request' },
      );
    await fixture.whenStable();

    expect(element.querySelector('mat-error')?.textContent).toContain(
      'Current password is incorrect',
    );
  });

  it('should confirm the change and empty the form', async () => {
    await submit('secret123', 'newsecret456', 'newsecret456');

    const request = http.expectOne('/api/auth/change-password');
    expect(request.request.body).toEqual({
      currentPassword: 'secret123',
      password: 'newsecret456',
      confirmPassword: 'newsecret456',
    });
    request.flush(null, { status: 204, statusText: 'No Content' });
    await fixture.whenStable();

    expect(element.querySelector('[role="status"]')?.textContent).toContain('Password changed');
    expect(element.querySelector('mat-error')).toBeNull();
    expect(Array.from(element.querySelectorAll('input'), (input) => input.value)).toEqual([
      '',
      '',
      '',
    ]);
  });
});
