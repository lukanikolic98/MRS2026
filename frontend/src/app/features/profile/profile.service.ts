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

  /** Sends the chosen image and answers with the updated profile. */
  changeImage(image: File): Observable<Profile> {
    const body = new FormData();
    body.append('image', image);
    return this.http.post<Profile>('/api/profile/image', body);
  }

  /** Saves the region and biography. Empty text clears a field. */
  update(changes: { region: string; biography: string }): Observable<Profile> {
    return this.http.put<Profile>('/api/profile/me', changes);
  }

  /** The public profile of another user. */
  profileOf(username: string): Observable<Profile> {
    return this.http.get<Profile>(`/api/profile/${encodeURIComponent(username)}`);
  }

  myProfile(): Observable<Profile> {
    return this.http.get<Profile>('/api/profile/me');
  }
}
