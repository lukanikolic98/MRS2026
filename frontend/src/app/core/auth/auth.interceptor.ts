import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, switchMap, throwError } from 'rxjs';

import { AuthService } from './auth.service';

/** When the access token has run out, gets a new one and repeats the request once. */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  // A 401 from logging in or refreshing is a real answer; only /me can be worth retrying.
  if (request.url.startsWith('/api/auth/') && request.url !== '/api/auth/me') {
    return next(request);
  }
  const auth = inject(AuthService);
  return next(request).pipe(
    catchError((error: unknown) => {
      if (!(error instanceof HttpErrorResponse) || error.status !== 401) {
        return throwError(() => error);
      }
      return auth.refresh().pipe(
        catchError(() => throwError(() => error)),
        switchMap(() => next(request)),
      );
    }),
  );
};
