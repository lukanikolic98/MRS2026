import { ChangeDetectionStrategy, Component } from '@angular/core';

/** The profile on the left and, next to it, what the visitor came to see. */
@Component({
  selector: 'app-profile-layout',
  templateUrl: './profile-layout.html',
  styleUrl: './profile-layout.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ProfileLayout {}
