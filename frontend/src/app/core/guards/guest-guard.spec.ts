import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot, UrlTree } from '@angular/router';
import { ErrorMessage } from '../services/error-message';
import { guestGuard } from './guest-guard';

describe('guestGuard', () => {
  const urlTree = {} as UrlTree;
  const router = {
    createUrlTree: vi.fn(() => urlTree),
  };
  const route = {} as ActivatedRouteSnapshot;
  const state = {} as RouterStateSnapshot;
  let notifications: ErrorMessage;

  const executeGuard = () =>
    TestBed.runInInjectionContext(() => guestGuard(route, state));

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

  it('allows access when there is no token', () => {
    expect(executeGuard()).toBe(true);
  });

  it('notifies and redirects when a token exists', () => {
    localStorage.setItem('jwtToken', 'token');

    expect(executeGuard()).toBe(urlTree);
    expect(notifications.show).toHaveBeenCalledWith('You are already logged in.');
    expect(router.createUrlTree).toHaveBeenCalledWith(['/home']);
  });
});
