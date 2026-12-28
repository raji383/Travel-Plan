import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core/primitives/di';
import { Router } from '@angular/router';
import { catchError, finalize, Observable, retry, shareReplay, switchMap, throwError, timer } from 'rxjs';
import { ErrorMessage } from '../services/error-message';
import { AuthResponse } from '../../shared/models/auth';
import { AuthService } from '../services/auth.service';

let refresh$: Observable<AuthResponse> | null = null;

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const token = localStorage.getItem('jwtToken');
  const router = inject(Router);
  const errorMessage = inject(ErrorMessage);
  const auth = inject(AuthService);
  const isLogoutRequest = req.url.endsWith('/api/auth/logout');

  let authReq = req;
  if (token) {
    authReq = req.clone({
      setHeaders: {
        Authorization: `Bearer ${token}`,
      },
    });
  }
  return next(authReq).pipe(
    catchError((error: unknown) => {
      if (error instanceof HttpErrorResponse && error.status === 401 && token
        && !req.url.endsWith('/api/auth/refresh') && !isLogoutRequest) {
        refresh$ ??= auth.refresh().pipe(
          retry({
            count: 3,
            delay: refreshError => refreshError instanceof HttpErrorResponse && refreshError.status === 409
              ? timer(250)
              : throwError(() => refreshError),
          }),
          finalize(() => (refresh$ = null)),
          shareReplay(1),
        );

        return refresh$.pipe(
          catchError(() => {
            localStorage.removeItem('jwtToken');
            router.navigate(['/login']);
            errorMessage.show(error);
            return throwError(() => error);
          }),
          switchMap(response => next(authReq.clone({
            setHeaders: { Authorization: `Bearer ${response.token}` },
          })).pipe(
            catchError((retryError: HttpErrorResponse) => {
              errorMessage.show(retryError);
              return throwError(() => retryError);
            }),
          )),
        );
      }

      if (error instanceof HttpErrorResponse && error.status === 401 && token) {
        localStorage.removeItem('jwtToken');
        router.navigate(['/login']);
      }

      if (error instanceof HttpErrorResponse) {
        errorMessage.show(error);
      }

      return throwError(() => error);
    }),
  );
};
