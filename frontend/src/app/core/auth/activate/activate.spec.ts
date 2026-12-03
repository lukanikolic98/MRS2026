import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { Activate } from './activate';

describe('Activate', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  function open(token?: string) {
    const fixture = TestBed.createComponent(Activate);
    fixture.componentRef.setInput('token', token);
    fixture.detectChanges();
    const text = () => {
      fixture.detectChanges();
      return (fixture.nativeElement as HTMLElement).textContent;
    };
    return { text };
  }

  it('should send the token and report success', () => {
    const page = open('abc');

    const request = http.expectOne('/api/auth/activate');
    expect(request.request.body).toEqual({ token: 'abc' });
    request.flush(null, { status: 204, statusText: 'No Content' });

    expect(page.text()).toContain('Account activated');
  });

  it('should report a link that no longer works', () => {
    const page = open('used');

    http.expectOne('/api/auth/activate').flush({}, { status: 400, statusText: 'Bad Request' });

    expect(page.text()).toContain("This link doesn't work");
  });

  it('should offer a retry when the server fails', () => {
    const page = open('abc');

    http.expectOne('/api/auth/activate').flush({}, { status: 500, statusText: 'Server Error' });

    expect(page.text()).toContain('Try again');
  });

  it('should not call the server without a token', () => {
    const page = open();

    http.expectNone('/api/auth/activate');
    expect(page.text()).toContain("This link doesn't work");
  });
});
