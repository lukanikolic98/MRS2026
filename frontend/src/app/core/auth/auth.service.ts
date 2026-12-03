import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export interface RegisterRequest {
  username: string;
  email: string;
  password: string;
  confirmPassword: string;
}

export interface RegisteredUser {
  id: number;
  username: string;
  email: string;
  role: string;
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);

  register(request: RegisterRequest): Observable<RegisteredUser> {
    return this.http.post<RegisteredUser>('/api/auth/register', request);
  }

  activate(token: string): Observable<void> {
    return this.http.post<void>('/api/auth/activate', { token });
  }
}
