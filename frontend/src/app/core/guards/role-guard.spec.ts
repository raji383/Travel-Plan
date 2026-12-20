import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot, UrlTree } from '@angular/router';
import { ErrorMessage } from '../services/error-message';
import { roleGuard } from './role-guard';

describe('roleGuard', () => {
  const urlTree = {} as UrlTree;
  const router = {
    navigate: vi.fn(),
    createUrlTree: vi.fn(() => urlTree),
  };
  const route = {} as ActivatedRouteSnapshot;
  const state = { url: '' } as RouterStateSnapshot;
  let notifications: ErrorMessage;

  const executeGuard = (roles: string[]) =>
    TestBed.runInInjectionContext(() => roleGuard(roles)(route, state));
  const tokenForRoles = (roles: string[]) =>
    `header.${btoa(JSON.stringify({ role: roles, exp: 9999999999 }))}.signature`;

  beforeEach(() => {
    localStorage.removeItem('jwtToken');
    router.createUrlTree.mockClear();
    TestBed.configureTestingModule({
      providers: [{ provide: Router, useValue: router }],
    });
    notifications = TestBed.inject(ErrorMessage);
    vi.spyOn(notifications, 'show');
  });

  afterEach(() => {
    localStorage.removeItem('jwtToken');
    notifications.dismiss();
  });

  it('allows access when the token includes an allowed role', () => {
    localStorage.setItem('jwtToken', tokenForRoles(['ADMIN']));

    expect(executeGuard(['ADMIN'])).toBe(true);
  });

  it('redirects when the token does not include an allowed role', () => {
    localStorage.setItem('jwtToken', tokenForRoles(['TRAVELER']));

    expect(executeGuard(['ADMIN'])).toBe(urlTree);
    expect(notifications.show).toHaveBeenCalledWith(
      'You do not have permission to view this page.',
    );
    expect(router.createUrlTree).toHaveBeenCalledWith(['/home']);
    expect(localStorage.getItem('jwtToken')).toBe(tokenForRoles(['TRAVELER']));
  });

  it('redirects to login when there is no token', () => {
    expect(executeGuard(['ADMIN'])).toBe(urlTree);
    expect(notifications.show).toHaveBeenCalledWith(
      'You must be logged in to view this page.',
    );
    expect(router.createUrlTree).toHaveBeenCalledWith(
      ['/login'],
      { queryParams: { returnUrl: '' } },
    );
  });

  it('redirects to login when the token cannot be decoded', () => {
    localStorage.setItem('jwtToken', 'invalid');

    expect(executeGuard(['ADMIN'])).toBe(urlTree);
    expect(notifications.show).toHaveBeenCalledWith(
      'Your session is invalid. Please sign in again.',
    );
    expect(router.createUrlTree).toHaveBeenCalledWith(['/login']);
    expect(localStorage.getItem('jwtToken')).toBeNull();
  });
});
