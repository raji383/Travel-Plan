import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { ErrorMessage } from './error-message';

describe('ErrorMessage', () => {
  let service: ErrorMessage;

  beforeEach(() => {
    TestBed.configureTestingModule({});
    service = TestBed.inject(ErrorMessage);
  });

  afterEach(() => service.dismiss());

  it('should be created', () => {
    expect(service).toBeTruthy();
  });

  it('shows the backend message from its error response', () => {
    service.show(new HttpErrorResponse({
      error: { code: 'BAD_REQUEST', message: 'Invalid destination', details: {} },
      status: 400,
    }));

    expect(service.currentMessage()).toBe('Invalid destination');
  });

  it('extracts the message from a JSON-text error response and omits empty details', () => {
    service.show(new HttpErrorResponse({
      error: '{"code":"FORBIDDEN","message":"Only draft travels can be deleted","details":{}}',
      status: 403,
    }));

    expect(service.currentMessage()).toBe('Only draft travels can be deleted');
  });

  it('includes non-empty backend details with the message', () => {
    service.show(new HttpErrorResponse({
      error: {
        code: 'VALIDATION_FAILED',
        message: 'Invalid data provided',
        details: { title: 'must not be blank', description: '' },
      },
      status: 400,
    }));

    expect(service.currentMessage()).toBe('Invalid data provided — title: must not be blank');
  });

  it('shows a default when the backend response has no message', () => {
    service.show(new HttpErrorResponse({ error: { code: 'INTERNAL_ERROR' }, status: 500 }));

    expect(service.currentMessage()).toBe('Something went wrong. Please try again.');
  });

  it('uses a non-empty backend text response as the message', () => {
    service.show(new HttpErrorResponse({ error: ' Service unavailable ', status: 503 }));

    expect(service.currentMessage()).toBe('Service unavailable');
  });

  it('replaces an existing message and clears it after the timeout', () => {
    vi.useFakeTimers();
    service.show({ message: 'First error' });
    service.show({ message: 'Latest error' });

    expect(service.currentMessage()).toBe('Latest error');

    vi.advanceTimersByTime(5000);

    expect(service.currentMessage()).toBeNull();
    vi.useRealTimers();
  });
});
