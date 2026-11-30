import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot } from '@angular/router';
import { ErrorMessage } from '../services/error-message';
import { authGuard } from './auth-guard';

describe('authGuard', () => {
  const router = { navigate: vi.fn() };
  const route = {} as ActivatedRouteSnapshot;
  const state = {} as RouterStateSnapshot;
  let notifications: ErrorMessage;

  const executeGuard = () =>
    TestBed.runInInjectionContext(() => authGuard(route, state));

  beforeEach(() => {
    localStorage.removeItem('jwtToken');
    router.navigate.mockClear();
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
    expect(router.navigate).not.toHaveBeenCalled();
  });

  it('notifies and redirects when no token exists', () => {
    expect(executeGuard()).toBe(false);
    expect(notifications.show).toHaveBeenCalledWith(
      'You must be logged in to access this page.',
    );
    expect(router.navigate).toHaveBeenCalledWith(['/login']);
  });
});
