import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';

import { AuthService } from './auth.service';

/** For pages that need a logged-in user. */
export const authGuard: CanActivateFn = (_route, state) =>
  inject(AuthService).currentUser() !== null ||
  inject(Router).createUrlTree(['/login'], { queryParams: { returnUrl: state.url } });

/** For the log in and sign up pages. */
export const guestGuard: CanActivateFn = () =>
  inject(AuthService).currentUser() === null || inject(Router).createUrlTree(['/']);
