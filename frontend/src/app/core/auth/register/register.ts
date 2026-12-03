import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import {
  AbstractControl,
  FormControl,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';

import { AuthService, RegisterRequest, User } from '../auth.service';

type Field = keyof RegisterRequest;

const MESSAGES: Record<Field, Record<string, string>> = {
  username: {
    required: 'Username is required',
    pattern: 'Use 3 to 30 letters, digits, dots, dashes or underscores',
  },
  email: {
    required: 'Email is required',
    pattern: 'Enter a valid email address',
  },
  password: {
    required: 'Password is required',
    pattern: 'Use at least 8 characters, with a letter and a digit',
  },
  confirmPassword: {
    required: 'Repeat the password',
    mismatch: 'Passwords do not match',
  },
};

function matchesPassword(control: AbstractControl): ValidationErrors | null {
  const password = control.parent?.get('password')?.value;
  return control.value && control.value !== password ? { mismatch: true } : null;
}

@Component({
  selector: 'app-register',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    MatButtonModule,
    MatCardModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
  ],
  templateUrl: './register.html',
  styleUrl: './register.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Register {
  private readonly auth = inject(AuthService);
  private readonly formBuilder = inject(NonNullableFormBuilder);

  protected readonly form = this.formBuilder.group({
    username: ['', [Validators.required, Validators.pattern(/^\s*[A-Za-z0-9._-]{3,30}\s*$/)]],
    email: ['', [Validators.required, Validators.pattern(/^\s*[^@\s]+@[^@\s]+\.[^@\s]+\s*$/)]],
    password: ['', [Validators.required, Validators.pattern(/^(?=.*\p{L})(?=.*\d).{8,}$/u)]],
    confirmPassword: ['', [Validators.required, matchesPassword]],
  });

  protected readonly submitting = signal(false);
  protected readonly showPassword = signal(false);
  protected readonly created = signal<User | null>(null);
  protected readonly failure = signal('');

  /** Emits on every value or validation change in the form. */
  private readonly formEvents = toSignal(this.form.events);

  protected readonly errors = computed(() => {
    this.formEvents();
    return {
      username: this.message('username'),
      email: this.message('email'),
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
    this.auth
      .register(this.form.getRawValue())
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: (user) => {
          this.form.reset();
          this.created.set(user);
        },
        error: (error: unknown) => this.showServerErrors(error),
      });
  }

  /** The server's own message if it sent one, otherwise ours for the failed validator. */
  private message(field: Field): string {
    const errors = this.form.controls[field].errors;
    if (!errors) {
      return '';
    }
    return errors['server'] ?? MESSAGES[field][Object.keys(errors)[0]] ?? '';
  }

  /** Places the messages sent by the server under the fields they belong to. */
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
      this.failure.set(messages['form'] ?? 'Registration failed. Please try again.');
    }
  }
}
