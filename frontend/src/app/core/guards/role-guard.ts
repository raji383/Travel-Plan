import { inject } from '@angular/core/primitives/di';
import { CanActivateFn, Router } from '@angular/router';
import { ErrorMessage } from '../services/error-message';
import { jwtDecode } from 'jwt-decode';

interface TokenPayload {
  sub: string;
  role: string[];
  exp: number;
}

export const roleGuard = (allowedRoles: string[]): CanActivateFn => {
  return (route, state) => {
    const router = inject(Router);
    const notifications = inject(ErrorMessage);

    const token = localStorage.getItem('jwtToken');

    if (!token) {
      notifications.show('You must be logged in to view this page.');

      return router.createUrlTree(['/login'], {
        queryParams: { returnUrl: state.url },
      });
    }

    try {
      const decodedToken = jwtDecode<TokenPayload>(token);

      const userRoles = decodedToken.role;

      const hasRole = allowedRoles.some(role =>
        userRoles?.includes(role)
      );

      if (hasRole) {
        return true;
      }

      notifications.show('You do not have permission to view this page.');

      return router.createUrlTree(['/home']);

    } catch {
      notifications.show('Your session is invalid. Please sign in again.');

      localStorage.removeItem('jwtToken');

      return router.createUrlTree(['/login']);
    }
  };
};
