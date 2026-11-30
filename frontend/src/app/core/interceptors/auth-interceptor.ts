import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core/primitives/di';
import { Router } from '@angular/router';
import { throwError } from 'rxjs/internal/observable/throwError';
import { catchError } from 'rxjs/internal/operators/catchError';
import { ErrorMessage } from '../services/error-message';

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const token = localStorage.getItem('jwtToken');
  const router = inject(Router);
  const errorMessage = inject(ErrorMessage);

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
