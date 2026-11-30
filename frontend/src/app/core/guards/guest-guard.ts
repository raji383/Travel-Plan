import { inject } from '@angular/core/primitives/di';
import { CanActivateFn, Router } from '@angular/router';
import { ErrorMessage } from '../services/error-message';

export const guestGuard: CanActivateFn = (route, state) => {
  const router = inject(Router);
  const notifications = inject(ErrorMessage);
  const token = localStorage.getItem('jwtToken');
  if (token) {
    notifications.show('You are already logged in.');
    return router.createUrlTree(['/']);
  }
  return true;
};
