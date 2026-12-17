import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, input, signal } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import {
  FormControl,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';

import { AuthService } from '../auth.service';
import { PASSWORD_MESSAGES, PASSWORD_PATTERN, matchesPassword } from '../password';

type Outcome = 'pending' | 'done' | 'invalid';

@Component({
  selector: 'app-reset-password',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    MatButtonModule,
    MatCardModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
  ],
  templateUrl: './reset-password.html',
  styleUrl: './reset-password.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ResetPassword {
  private readonly auth = inject(AuthService);
  private readonly formBuilder = inject(NonNullableFormBuilder);

  /** Bound from the `token` query parameter of the emailed link. */
  readonly token = input<string>();

  protected readonly form = this.formBuilder.group({
    password: ['', [Validators.required, Validators.pattern(PASSWORD_PATTERN)]],
    confirmPassword: ['', [Validators.required, matchesPassword]],
  });

  protected readonly submitting = signal(false);
  protected readonly showPassword = signal(false);
  protected readonly failure = signal('');
  private readonly outcome = signal<Outcome>('pending');

  /** A link without a token is as unusable as one the server has refused. */
  protected readonly view = computed<Outcome>(() => (this.token() ? this.outcome() : 'invalid'));

  private readonly formEvents = toSignal(this.form.events);

  protected readonly errors = computed(() => {
    this.formEvents();
    return {
      password: this.message('password'),
      confirmPassword: this.message('confirmPassword'),
    };
  });

  constructor() {
    const { password, confirmPassword } = this.form.controls;
    password.valueChanges
      .pipe(takeUntilDestroyed())
      .subscribe(() => confirmPassword.updateValueAndValidity());
  }

  protected submit(): void {
    const token = this.token();
    if (this.submitting() || !token) {
      return;
    }
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.submitting.set(true);
    this.failure.set('');
    this.auth
      .resetPassword({ token, ...this.form.getRawValue() })
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: () => this.outcome.set('done'),
        error: (error: unknown) => this.showServerErrors(error),
      });
  }

  private message(field: 'password' | 'confirmPassword'): string {
    const errors = this.form.controls[field].errors;
    if (!errors) {
      return '';
    }
    return errors['server'] ?? PASSWORD_MESSAGES[field][Object.keys(errors)[0]] ?? '';
  }

  private showServerErrors(error: unknown): void {
    const messages: Record<string, string> =
      error instanceof HttpErrorResponse ? (error.error?.errors ?? {}) : {};
    if (messages['token']) {
      this.outcome.set('invalid');
      return;
    }
    const rejected = Object.entries<FormControl<string>>(this.form.controls).filter(
      ([field]) => messages[field],
    );
    for (const [field, control] of rejected) {
      control.setErrors({ server: messages[field] });
      control.markAsTouched();
    }
    if (rejected.length === 0) {
      this.failure.set(messages['form'] ?? 'Could not change the password. Please try again.');
    }
  }
}
