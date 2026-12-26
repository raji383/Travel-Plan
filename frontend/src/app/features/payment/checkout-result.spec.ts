import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';

import { CheckoutPaymentService } from '../../core/services/checkout-payment.service';
import { CheckoutPayment, CheckoutPaymentMethod } from '../../shared/models/payment';
import { CheckoutResult } from './checkout-result';

describe('CheckoutResult', () => {
  let fixture: ComponentFixture<CheckoutResult>;
  let routeSnapshot: { data: Record<string, unknown>; queryParamMap: ReturnType<typeof convertToParamMap> };
  const paymentService = { capture: vi.fn() };

  const payment: CheckoutPayment = {
    id: 'payment-1',
    subscriptionId: 'subscription-1',
    provider: 'PAYPAL' as CheckoutPayment['provider'],
    method: CheckoutPaymentMethod.PAYPAL,
    status: 'SUCCEEDED',
    amount: 800,
    currency: 'MAD',
    providerOrderId: 'order-1',
    failureReason: null,
    createdAt: '2026-06-01T12:00:00Z',
    completedAt: '2026-06-01T12:05:00Z',
    approveUrl: null,
  };

  beforeEach(async () => {
    routeSnapshot = {
      data: {},
      queryParamMap: convertToParamMap({ paymentId: payment.id }),
    };
    paymentService.capture.mockReset().mockReturnValue(of(payment));

    await TestBed.configureTestingModule({
      imports: [CheckoutResult],
      providers: [
        provideRouter([]),
        { provide: ActivatedRoute, useValue: { snapshot: routeSnapshot } },
        { provide: CheckoutPaymentService, useValue: paymentService },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(CheckoutResult);
    fixture.detectChanges();
  });

  it('captures a returned payment and displays confirmation', () => {
    expect(paymentService.capture).toHaveBeenCalledWith(payment.id);
    expect(fixture.componentInstance.state()).toBe('success');
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Payment complete');
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('travel place is confirmed');
  });

  it('shows pending status and allows checking again', () => {
    paymentService.capture.mockReturnValue(of({ ...payment, status: 'PROCESSING' }));
    paymentService.capture.mockClear();
    fixture = TestBed.createComponent(CheckoutResult);
    fixture.detectChanges();

    expect(fixture.componentInstance.state()).toBe('pending');
    paymentService.capture.mockReturnValue(of(payment));
    (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>('.primary-button')?.click();
    fixture.detectChanges();

    expect(paymentService.capture).toHaveBeenCalledTimes(2);
    expect(fixture.componentInstance.state()).toBe('success');
  });

  it('surfaces a backend capture error and keeps retry available', () => {
    paymentService.capture.mockReturnValue(throwError(() => new HttpErrorResponse({
      status: 502,
      error: { message: 'We are verifying your payment.' },
    })));
    fixture = TestBed.createComponent(CheckoutResult);
    fixture.detectChanges();

    expect(fixture.componentInstance.state()).toBe('failed');
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('We are verifying your payment.');
    expect((fixture.nativeElement as HTMLElement).querySelector('.primary-button')).toBeTruthy();
  });

  it('shows the cancellation result without calling capture', () => {
    routeSnapshot.data = { checkoutCancelled: true };
    paymentService.capture.mockClear();
    fixture = TestBed.createComponent(CheckoutResult);
    fixture.detectChanges();

    expect(fixture.componentInstance.state()).toBe('cancelled');
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Checkout cancelled');
    expect(paymentService.capture).not.toHaveBeenCalled();
  });

  it('shows a useful error when the return URL has no payment id', () => {
    routeSnapshot.queryParamMap = convertToParamMap({});
    paymentService.capture.mockClear();
    fixture = TestBed.createComponent(CheckoutResult);
    fixture.detectChanges();

    expect(fixture.componentInstance.state()).toBe('failed');
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('could not find the payment');
    expect(paymentService.capture).not.toHaveBeenCalled();
  });

  it('formats a failed payment status when the server has no failure reason', () => {
    paymentService.capture.mockReturnValue(of({ ...payment, status: 'FAILED', failureReason: null }));
    paymentService.capture.mockClear();
    fixture = TestBed.createComponent(CheckoutResult);
    fixture.detectChanges();

    expect(fixture.componentInstance.state()).toBe('failed');
    expect(fixture.componentInstance.message()).toBe('Payment status: failed.');
  });

  it('shows network and authentication capture errors clearly', () => {
    paymentService.capture.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 0 })));
    paymentService.capture.mockClear();
    fixture = TestBed.createComponent(CheckoutResult);
    fixture.detectChanges();
    expect(fixture.componentInstance.message()).toContain('could not reach the payment service');

    paymentService.capture.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 401 })));
    fixture = TestBed.createComponent(CheckoutResult);
    fixture.detectChanges();
    expect(fixture.componentInstance.message()).toContain('session may have expired');
  });

  it('uses a safe retry message for provider errors without a backend message', () => {
    paymentService.capture.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 502 })));
    paymentService.capture.mockClear();
    fixture = TestBed.createComponent(CheckoutResult);
    fixture.detectChanges();

    expect(fixture.componentInstance.message()).toContain('It is safe to check again');
  });
});
