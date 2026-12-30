import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export interface AdminUser {
  id: number;
  username: string;
  email: string;
  role: 'ROLE_USER' | 'ROLE_ADMIN';
}

@Injectable({ providedIn: 'root' })
export class AdminService {
  private readonly http = inject(HttpClient);

  /** Active users whose username or email contains the text. */
  findUsers(query: string): Observable<AdminUser[]> {
    return this.http.get<AdminUser[]>('/api/admin/users', {
      params: new HttpParams({ fromObject: { query } }),
    });
  }

  grantAdmin(user: AdminUser): Observable<AdminUser> {
    return this.http.post<AdminUser>(`/api/admin/users/${user.id}/admin`, null);
  }
}
