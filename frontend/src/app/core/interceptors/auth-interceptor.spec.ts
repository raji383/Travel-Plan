import {
  HttpErrorResponse,
  HttpHandlerFn,
  HttpRequest,
  HttpResponse,
} from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { of, throwError } from 'rxjs';
import { ErrorMessage } from '../services/error-message';
import { authInterceptor } from './auth-interceptor';
import { AuthService } from '../services/auth.service';

describe('authInterceptor', () => {
  const router = { navigate: vi.fn() };
  let errorMessage: ErrorMessage;
  const auth = { refresh: vi.fn(() => throwError(() => new HttpErrorResponse({ status: 401 }))) };

  const intercept = (request: HttpRequest<unknown>, next: HttpHandlerFn) =>
    TestBed.runInInjectionContext(() => authInterceptor(request, next));

  beforeEach(() => {
    localStorage.removeItem('jwtToken');
    router.navigate.mockClear();
    TestBed.configureTestingModule({
      providers: [
        { provide: Router, useValue: router },
        { provide: AuthService, useValue: auth },
      ],
    });
    errorMessage = TestBed.inject(ErrorMessage);
    vi.spyOn(errorMessage, 'show');
  });

  afterEach(() => {
    auth.refresh.mockClear();
    localStorage.removeItem('jwtToken');
    errorMessage.dismiss();
  });

  it('forwards a request without an authorization header when signed out', () => {
    const request = new HttpRequest('GET', '/api/trips');
    let forwardedRequest: HttpRequest<unknown> | undefined;
    const next: HttpHandlerFn = (forwarded) => {
      forwardedRequest = forwarded;
      return of(new HttpResponse());
    };

    intercept(request, next).subscribe();

    expect(forwardedRequest).toBe(request);
  });

  it('adds the bearer token to authenticated requests', () => {
    localStorage.setItem('jwtToken', 'access-token');
    const request = new HttpRequest('GET', '/api/trips');
    let forwardedRequest: HttpRequest<unknown> | undefined;
    const next: HttpHandlerFn = (forwarded) => {
      forwardedRequest = forwarded;
      return of(new HttpResponse());
    };

    intercept(request, next).subscribe();

    expect(forwardedRequest?.headers.get('Authorization')).toBe('Bearer access-token');
  });

  it('clears an invalid token and notifies the caller on 401', () => {
    localStorage.setItem('jwtToken', 'expired-token');
    const response = new HttpErrorResponse({
      status: 401,
      statusText: 'Unauthorized',
    });
    let caughtError: unknown;

    intercept(new HttpRequest('GET', '/api/trips'), () => throwError(() => response))
      .subscribe({ error: (error: unknown) => (caughtError = error) });

    expect(localStorage.getItem('jwtToken')).toBeNull();
    expect(router.navigate).toHaveBeenCalledWith(['/login']);
    expect(errorMessage.show).toHaveBeenCalledWith(response);
    expect(caughtError).toBe(response);
  });

  it('shows other HTTP errors without clearing the token or redirecting', () => {
    localStorage.setItem('jwtToken', 'valid-token');
    const response = new HttpErrorResponse({ status: 500, statusText: 'Server Error' });

    intercept(new HttpRequest('GET', '/api/trips'), () => throwError(() => response))
      .subscribe({ error: () => undefined });

    expect(localStorage.getItem('jwtToken')).toBe('valid-token');
    expect(router.navigate).not.toHaveBeenCalled();
    expect(errorMessage.show).toHaveBeenCalledWith(response);
  });

  it('rethrows non-HTTP errors without displaying a backend message', () => {
    const failure = new Error('unexpected');
    let caughtError: unknown;

    intercept(new HttpRequest('GET', '/api/trips'), () => throwError(() => failure))
      .subscribe({ error: (error: unknown) => (caughtError = error) });

    expect(errorMessage.show).not.toHaveBeenCalled();
    expect(caughtError).toBe(failure);
  });
});
