import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { authInterceptor } from './auth.interceptor';
import { AuthService } from './auth.service';

const CHEF = { id: 1, username: 'chef', email: 'chef@example.com', role: 'ROLE_USER' };
const UNAUTHORIZED = { status: 401, statusText: 'Unauthorized' };

describe('authInterceptor', () => {
  let client: HttpClient;
  let http: HttpTestingController;
  let auth: AuthService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    client = TestBed.inject(HttpClient);
    http = TestBed.inject(HttpTestingController);
    auth = TestBed.inject(AuthService);
  });

  afterEach(() => http.verify());

  it('should restore a session by refreshing and asking again', () => {
    auth.restoreSession().subscribe();

    http.expectOne('/api/auth/me').flush(null, UNAUTHORIZED);
    http.expectOne('/api/auth/refresh').flush(CHEF);
    http.expectOne('/api/auth/me').flush(CHEF);

    expect(auth.currentUser()?.username).toBe('chef');
  });

  it('should refresh only once for requests that fail together', () => {
    const answers: unknown[] = [];
    client.get('/api/first').subscribe((answer) => answers.push(answer));
    client.get('/api/second').subscribe((answer) => answers.push(answer));

    http.expectOne('/api/first').flush(null, UNAUTHORIZED);
    http.expectOne('/api/second').flush(null, UNAUTHORIZED);
    http.expectOne('/api/auth/refresh').flush(CHEF);
    http.expectOne('/api/first').flush('one');
    http.expectOne('/api/second').flush('two');

    expect(answers).toEqual(['one', 'two']);
  });

  it('should forget the user when the session cannot be refreshed', () => {
    auth.login({ login: 'chef', password: 'secret123' }).subscribe();
    http.expectOne('/api/auth/login').flush(CHEF);
    let status = 0;
    client.get('/api/first').subscribe({ error: (error) => (status = error.status) });

    http.expectOne('/api/first').flush(null, UNAUTHORIZED);
    http.expectOne('/api/auth/refresh').flush(null, UNAUTHORIZED);

    expect(status).toBe(401);
    expect(auth.currentUser()).toBeNull();
  });

  it('should not refresh after a failed log in', () => {
    auth.login({ login: 'chef', password: 'wrong' }).subscribe({ error: () => undefined });

    http.expectOne('/api/auth/login').flush(null, UNAUTHORIZED);

    http.expectNone('/api/auth/refresh');
  });
});
