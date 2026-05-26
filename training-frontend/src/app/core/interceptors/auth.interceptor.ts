import { HttpErrorResponse, HttpInterceptorFn, HttpRequest } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, switchMap, throwError } from 'rxjs';

import { environment } from '../../../environments/environment';
import { AuthService } from '../services/auth.service';

export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const authService = inject(AuthService);
  const router = inject(Router);

  if (!request.url.startsWith(environment.apiBaseUrl)) {
    return next(request);
  }

  if (authService.shouldRefreshAccessToken()) {
    return authService.refreshToken().pipe(
      switchMap(() => next(withAccessToken(request, authService.getAccessToken()))),
      catchError((error: unknown) => handleAuthFailure(error, authService, router))
    );
  }

  return next(withAccessToken(request, authService.getAccessToken())).pipe(
    catchError((error: unknown) => {
      if (error instanceof HttpErrorResponse && error.status === 401) {
        return authService.refreshToken().pipe(
          switchMap(() => next(withAccessToken(request, authService.getAccessToken()))),
          catchError((refreshError: unknown) => handleAuthFailure(refreshError, authService, router))
        );
      }
      return throwError(() => error);
    })
  );
};

function withAccessToken(request: HttpRequest<unknown>, token: string | null): HttpRequest<unknown> {
  if (!token) {
    return request;
  }
  return request.clone({
    setHeaders: {
      Authorization: `Bearer ${token}`
    }
  });
}

function handleAuthFailure(error: unknown, authService: AuthService, router: Router) {
  authService.logout(false);
  void router.navigate(['/login'], { queryParams: { reason: 'session-expired' } });
  return throwError(() => error);
}

