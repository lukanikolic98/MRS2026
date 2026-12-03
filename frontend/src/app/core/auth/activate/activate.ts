import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, inject, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { RouterLink } from '@angular/router';

import { AuthService } from '../auth.service';

type Status = 'activating' | 'activated' | 'invalid' | 'failed';

@Component({
  selector: 'app-activate',
  imports: [MatButtonModule, MatCardModule, MatIconModule, MatProgressSpinnerModule, RouterLink],
  templateUrl: './activate.html',
  styleUrl: './activate.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Activate implements OnInit {
  private readonly auth = inject(AuthService);

  /** Bound from the `token` query parameter of the emailed link. */
  readonly token = input<string>();

  protected readonly status = signal<Status>('activating');

  ngOnInit(): void {
    this.activate();
  }

  protected activate(): void {
    const token = this.token();
    if (!token) {
      this.status.set('invalid');
      return;
    }
    this.status.set('activating');
    this.auth.activate(token).subscribe({
      next: () => this.status.set('activated'),
      error: (error: unknown) =>
        this.status.set(
          error instanceof HttpErrorResponse && error.status === 400 ? 'invalid' : 'failed',
        ),
    });
  }
}
