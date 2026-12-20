import { inject } from '@angular/core/primitives/di';
import { CanActivateFn, Router } from '@angular/router';
import { ErrorMessage } from '../services/error-message';


export const authGuard: CanActivateFn = (route, state) => {
  const router = inject(Router);
  const notifications = inject(ErrorMessage);

  const token = localStorage.getItem('jwtToken');

  if (!token) {
    notifications.show('You must be logged in to access this page.');

    return router.createUrlTree(['/login'], {
      queryParams: { returnUrl: state.url },
    });
  }

  return true;
};
