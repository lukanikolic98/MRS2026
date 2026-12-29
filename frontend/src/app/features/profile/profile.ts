import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { RouterLink } from '@angular/router';

import { ChangePassword } from './change-password/change-password';
import { ProfileDetails } from './profile-details/profile-details';
import { ProfileEdit } from './profile-edit/profile-edit';
import { ProfileImage } from './profile-image/profile-image';
import { ProfileLayout } from './profile-layout/profile-layout';
import { ProfileRecipes } from './profile-recipes/profile-recipes';
import { Profile as ProfileData, ProfileService } from './profile.service';

@Component({
  selector: 'app-profile',
  imports: [
    ChangePassword,
    ProfileImage,
    ProfileEdit,
    ProfileLayout,
    ProfileDetails,
    ProfileRecipes,
    MatButtonModule,
    MatCardModule,
    MatIconModule,
    MatProgressSpinnerModule,
    RouterLink,
  ],
  templateUrl: './profile.html',
  styleUrl: './profile.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Profile implements OnInit {
  private readonly profiles = inject(ProfileService);

  protected readonly profile = signal<ProfileData | null>(null);
  protected readonly failed = signal(false);
  protected readonly editing = signal(false);
  /** What the middle shows: the recipes, or the form to change the password. */
  protected readonly view = signal<'recipes' | 'password'>('recipes');

  ngOnInit(): void {
    this.load();
  }

  /** A recipe was deleted from the list, so the card shows one recipe less. */
  protected recipeDeleted(): void {
    this.profile.update((current) =>
      current
        ? { ...current, publishedRecipes: Math.max(0, current.publishedRecipes - 1) }
        : current,
    );
  }

  protected load(): void {
    this.failed.set(false);
    this.profiles.myProfile().subscribe({
      next: (profile) => this.profile.set(profile),
      error: () => this.failed.set(true),
    });
  }
}
