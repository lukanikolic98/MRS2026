import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';

import { Profile } from '../profile.service';

/** The public facts about a user. The same list is shown on every profile. */
@Component({
  selector: 'app-profile-details',
  imports: [MatIconModule],
  templateUrl: './profile-details.html',
  styleUrl: './profile-details.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ProfileDetails {
  readonly profile = input.required<Profile>();
}
