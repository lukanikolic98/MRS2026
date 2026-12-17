import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

/** What others see about a user. Empty fields are null. */
export interface Profile {
  username: string;
  profileImage: string | null;
  region: string | null;
  biography: string | null;
  publishedRecipes: number;
}

@Injectable({ providedIn: 'root' })
export class ProfileService {
  private readonly http = inject(HttpClient);

  myProfile(): Observable<Profile> {
    return this.http.get<Profile>('/api/profile/me');
  }
}
