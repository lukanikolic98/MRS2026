import { AbstractControl, ValidationErrors } from '@angular/forms';

/** At least 8 characters, with a letter and a digit. Matches the rule on the server. */
export const PASSWORD_PATTERN = /^(?=.*\p{L})(?=.*\d).{8,}$/u;

/** Messages for the validators below, by field. */
export const PASSWORD_MESSAGES: Record<'password' | 'confirmPassword', Record<string, string>> = {
  password: {
    required: 'Password is required',
    pattern: 'Use at least 8 characters, with a letter and a digit',
  },
  confirmPassword: {
    required: 'Repeat the password',
    mismatch: 'Passwords do not match',
  },
};

/** For the repeat field: it has to equal the sibling `password` field. */
export function matchesPassword(control: AbstractControl): ValidationErrors | null {
  const password = control.parent?.get('password')?.value;
  return control.value && control.value !== password ? { mismatch: true } : null;
}
