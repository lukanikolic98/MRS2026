import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { Observable, catchError, of, tap } from 'rxjs';

export interface RegisterRequest {
  username: string;
  email: string;
  password: string;
  confirmPassword: string;
}

export interface LoginRequest {
  login: string;
  password: string;
}

export interface User {
  id: number;
  username: string;
  email: string;
  role: string;
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);

  private readonly user = signal<User | null>(null);

  /** The logged-in user, or null. The token itself is in a cookie that scripts cannot read. */
  readonly currentUser = this.user.asReadonly();

  login(request: LoginRequest): Observable<User> {
    return this.http
      .post<User>('/api/auth/login', request)
      .pipe(tap((user) => this.user.set(user)));
  }

  logout(): Observable<void> {
    return this.http.post<void>('/api/auth/logout', null).pipe(tap(() => this.user.set(null)));
  }

  /** Asks the server who the cookie belongs to. Also fetches the CSRF cookie. */
  restoreSession(): Observable<User | null> {
    return this.http.get<User>('/api/auth/me').pipe(
      catchError(() => of(null)),
      tap((user) => this.user.set(user)),
    );
  }

  register(request: RegisterRequest): Observable<User> {
    return this.http.post<User>('/api/auth/register', request);
  }

  activate(token: string): Observable<void> {
    return this.http.post<void>('/api/auth/activate', { token });
  }
}
