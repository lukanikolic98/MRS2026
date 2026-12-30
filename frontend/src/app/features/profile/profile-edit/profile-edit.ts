import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { finalize } from 'rxjs';

import { Profile, ProfileService } from '../profile.service';

@Component({
  selector: 'app-profile-edit',
  imports: [ReactiveFormsModule, MatButtonModule, MatFormFieldModule, MatInputModule],
  templateUrl: './profile-edit.html',
  styleUrl: './profile-edit.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ProfileEdit implements OnInit {
  private readonly profiles = inject(ProfileService);
  private readonly formBuilder = inject(NonNullableFormBuilder);

  readonly profile = input.required<Profile>();
  /** Emits the updated profile once it is saved. */
  readonly saved = output<Profile>();
  readonly cancelled = output<void>();

  protected readonly form = this.formBuilder.group({
    region: ['', Validators.maxLength(100)],
    biography: ['', Validators.maxLength(1000)],
  });

  protected readonly saving = signal(false);
  protected readonly failure = signal('');

  ngOnInit(): void {
    const { region, biography } = this.profile();
    this.form.setValue({ region: region ?? '', biography: biography ?? '' });
  }

  protected submit(): void {
    if (this.saving() || this.form.invalid) {
      return;
    }
    this.saving.set(true);
    this.failure.set('');
    this.profiles
      .update(this.form.getRawValue())
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (profile) => this.saved.emit(profile),
        error: (error: unknown) => {
          const fields: Record<string, string> =
            error instanceof HttpErrorResponse ? (error.error?.errors ?? {}) : {};
          for (const name of ['region', 'biography'] as const) {
            if (fields[name]) {
              this.form.controls[name].setErrors({ server: fields[name] });
            }
          }
          if (!fields['region'] && !fields['biography']) {
            this.failure.set("We couldn't save your profile. Please try again.");
          }
        },
      });
  }
}
