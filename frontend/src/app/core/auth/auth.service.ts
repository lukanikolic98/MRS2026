import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, catchError, finalize, of, shareReplay, tap, throwError } from 'rxjs';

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

export interface ResetPasswordRequest {
  token: string;
  password: string;
  confirmPassword: string;
}

export interface ChangePasswordRequest {
  currentPassword: string;
  password: string;
  confirmPassword: string;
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

  private pendingRefresh?: Observable<User>;

  /** The logged-in user, or null. The tokens are in cookies that scripts cannot read. */
  readonly currentUser = this.user.asReadonly();

  readonly isAdmin = computed(() => this.user()?.role === 'ROLE_ADMIN');

  login(request: LoginRequest): Observable<User> {
    return this.http
      .post<User>('/api/auth/login', request)
      .pipe(tap((user) => this.user.set(user)));
  }

  /** Forgets the user even if the server cannot be reached. */
  logout(): Observable<void> {
    const forget = () => this.user.set(null);
    return this.http
      .post<void>('/api/auth/logout', null)
      .pipe(tap({ next: forget, error: forget }));
  }

  /**
   * Continues the session using the refresh token. Callers share one request, because each
   * refresh token works only once.
   */
  refresh(): Observable<User> {
    return (this.pendingRefresh ??= this.http.post<User>('/api/auth/refresh', null).pipe(
      tap((user) => this.user.set(user)),
      catchError((error: HttpErrorResponse) => {
        if (error.status === 401) {
          this.user.set(null);
        }
        return throwError(() => error);
      }),
      finalize(() => (this.pendingRefresh = undefined)),
      shareReplay(1),
    ));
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

  forgotPassword(email: string): Observable<void> {
    return this.http.post<void>('/api/auth/forgot-password', { email });
  }

  resetPassword(request: ResetPasswordRequest): Observable<void> {
    return this.http.post<void>('/api/auth/reset-password', request);
  }

  changePassword(request: ChangePasswordRequest): Observable<void> {
    return this.http.post<void>('/api/auth/change-password', request);
  }

  activate(token: string): Observable<void> {
    return this.http.post<void>('/api/auth/activate', { token });
  }
}
