import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, effect, inject, input, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';

import { AuthService } from '../../../core/auth/auth.service';
import { ProfileDetails } from '../profile-details/profile-details';
import { ProfileLayout } from '../profile-layout/profile-layout';
import { ProfileRecipes } from '../profile-recipes/profile-recipes';
import { Profile, ProfileService } from '../profile.service';

/** Another user's profile: the same public data as one's own, with nothing to edit. */
@Component({
  selector: 'app-user-profile',
  imports: [
    ProfileDetails,
    ProfileLayout,
    ProfileRecipes,
    RouterLink,
    MatButtonModule,
    MatCardModule,
    MatIconModule,
    MatProgressSpinnerModule,
  ],
  templateUrl: './user-profile.html',
  styleUrl: './user-profile.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class UserProfile {
  private readonly profiles = inject(ProfileService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  /** From the route, /users/:username. */
  readonly username = input.required<string>();

  protected readonly profile = signal<Profile | null>(null);
  protected readonly status = signal<'loading' | 'missing' | 'failed' | 'loaded'>('loading');

  constructor() {
    effect(() => this.load(this.username()));
  }

  protected load(username = this.username()): void {
    if (this.auth.currentUser()?.username.toLowerCase() === username.toLowerCase()) {
      // One's own profile is the editable one.
      void this.router.navigateByUrl('/profile', { replaceUrl: true });
      return;
    }
    this.profile.set(null);
    this.status.set('loading');
    this.profiles.profileOf(username).subscribe({
      next: (profile) => {
        this.profile.set(profile);
        this.status.set('loaded');
      },
      error: (error: unknown) =>
        this.status.set(
          error instanceof HttpErrorResponse && error.status === 404 ? 'missing' : 'failed',
        ),
    });
  }
}
