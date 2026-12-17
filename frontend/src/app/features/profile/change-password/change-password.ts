import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import {
  FormControl,
  FormGroupDirective,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { finalize } from 'rxjs';

import { AuthService, ChangePasswordRequest } from '../../../core/auth/auth.service';
import { PASSWORD_MESSAGES, PASSWORD_PATTERN, matchesPassword } from '../../../core/auth/password';

type Field = keyof ChangePasswordRequest;

const MESSAGES: Record<Field, Record<string, string>> = {
  currentPassword: { required: 'Enter your current password' },
  ...PASSWORD_MESSAGES,
};

@Component({
  selector: 'app-change-password',
  imports: [
    ReactiveFormsModule,
    MatButtonModule,
    MatCardModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
  ],
  templateUrl: './change-password.html',
  styleUrl: './change-password.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ChangePassword {
  private readonly auth = inject(AuthService);
  private readonly formBuilder = inject(NonNullableFormBuilder);

  protected readonly form = this.formBuilder.group({
    currentPassword: ['', Validators.required],
    password: ['', [Validators.required, Validators.pattern(PASSWORD_PATTERN)]],
    confirmPassword: ['', [Validators.required, matchesPassword]],
  });

  private readonly formDirective = viewChild(FormGroupDirective);

  protected readonly submitting = signal(false);
  protected readonly showPassword = signal(false);
  protected readonly changed = signal(false);
  protected readonly failure = signal('');

  private readonly formEvents = toSignal(this.form.events);

  protected readonly errors = computed(() => {
    this.formEvents();
    return {
      currentPassword: this.message('currentPassword'),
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
    if (this.submitting()) {
      return;
    }
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.submitting.set(true);
    this.failure.set('');
    this.changed.set(false);
    this.auth
      .changePassword(this.form.getRawValue())
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: () => {
          // Also clears the "submitted" state, which is what shows the error messages.
          this.formDirective()?.resetForm();
          this.changed.set(true);
        },
        error: (error: unknown) => this.showServerErrors(error),
      });
  }

  private message(field: Field): string {
    const errors = this.form.controls[field].errors;
    if (!errors) {
      return '';
    }
    return errors['server'] ?? MESSAGES[field][Object.keys(errors)[0]] ?? '';
  }

  private showServerErrors(error: unknown): void {
    const messages: Record<string, string> =
      error instanceof HttpErrorResponse ? (error.error?.errors ?? {}) : {};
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
