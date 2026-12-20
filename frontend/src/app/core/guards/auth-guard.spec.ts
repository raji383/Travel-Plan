import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot } from '@angular/router';
import { ErrorMessage } from '../services/error-message';
import { authGuard } from './auth-guard';

describe('authGuard', () => {
  const urlTree = {} as import('@angular/router').UrlTree;
  const router = {
    createUrlTree: vi.fn(() => urlTree),
  };
  const route = {} as ActivatedRouteSnapshot;
  const state = { url: '' } as RouterStateSnapshot;
  let notifications: ErrorMessage;

  const executeGuard = () =>
    TestBed.runInInjectionContext(() => authGuard(route, state));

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

  it('allows access when a token exists', () => {
    localStorage.setItem('jwtToken', 'token');

    expect(executeGuard()).toBe(true);
    expect(router.createUrlTree).not.toHaveBeenCalled();
  });

  it('notifies and redirects when no token exists', () => {
    expect(executeGuard()).toBe(urlTree);
    expect(notifications.show).toHaveBeenCalledWith(
      'You must be logged in to access this page.',
    );
    expect(router.createUrlTree).toHaveBeenCalledWith(
      ['/login'],
      { queryParams: { returnUrl: '' } },
    );
  });
});
