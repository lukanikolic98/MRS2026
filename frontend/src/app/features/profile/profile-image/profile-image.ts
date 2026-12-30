import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  OnDestroy,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { finalize } from 'rxjs';

import { Profile, ProfileService } from '../profile.service';

const TYPES = ['image/png', 'image/jpeg', 'image/webp', 'image/gif'];
const MAX_BYTES = 2 * 1024 * 1024;

@Component({
  selector: 'app-profile-image',
  imports: [MatButtonModule, MatIconModule],
  templateUrl: './profile-image.html',
  styleUrl: './profile-image.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ProfileImage implements OnDestroy {
  private readonly profiles = inject(ProfileService);

  /** The saved image, or null for the default one. */
  readonly image = input<string | null>(null);
  readonly username = input.required<string>();
  /** Emits the updated profile once the new image is saved. */
  readonly changed = output<Profile>();

  protected readonly accept = TYPES.join(',');
  protected readonly chosen = signal<File | null>(null);
  protected readonly preview = signal<string | null>(null);
  protected readonly saving = signal(false);
  protected readonly failure = signal('');

  /** The chosen image until it is saved, then the saved one. */
  protected readonly shown = computed(() => this.preview() ?? this.image());

  protected choose(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    // Lets the same file be chosen again after cancelling.
    input.value = '';
    if (!file) {
      return;
    }
    if (!TYPES.includes(file.type)) {
      this.reject('Use a PNG, JPEG, WebP or GIF image');
    } else if (file.size > MAX_BYTES) {
      this.reject('The image is too large. Choose one up to 2 MB.');
    } else {
      this.failure.set('');
      this.select(file);
    }
  }

  protected save(): void {
    const file = this.chosen();
    if (!file || this.saving()) {
      return;
    }
    this.saving.set(true);
    this.failure.set('');
    this.profiles
      .changeImage(file)
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (profile) => {
          this.clear();
          this.changed.emit(profile);
        },
        error: (error: unknown) =>
          this.failure.set(
            (error instanceof HttpErrorResponse && error.error?.errors?.image) ||
              "We couldn't save the image. Please try again.",
          ),
      });
  }

  protected cancel(): void {
    this.failure.set('');
    this.clear();
  }

  ngOnDestroy(): void {
    this.clear();
  }

  private reject(message: string): void {
    this.clear();
    this.failure.set(message);
  }

  private select(file: File): void {
    this.clear();
    this.chosen.set(file);
    this.preview.set(URL.createObjectURL(file));
  }

  private clear(): void {
    const preview = this.preview();
    if (preview) {
      URL.revokeObjectURL(preview);
    }
    this.preview.set(null);
    this.chosen.set(null);
  }
}
