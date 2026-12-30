import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';

import { AuthService } from '../../core/services/auth.service';
import { AdminService } from '../../core/services/admin.service';
import { SubscriptionService } from '../../core/services/subscription.service';
import { CheckoutPaymentService } from '../../core/services/checkout-payment.service';
import { CheckoutRedirectService } from '../../core/services/checkout-redirect.service';
import { ManagerPayoutService } from '../../core/services/manager-payout.service';
import { CheckoutPaymentMethod, PaymentProvider } from '../../shared/models/payment';
import { FeedbackService } from '../../core/services/feedback.service';
import { ReportService } from '../../core/services/report.service';
import { TravelSubscription } from '../../shared/models/subscription';
import { Profile } from './profile';

describe('Profile', () => {
  let fixture: ComponentFixture<Profile>;
  const authService = { getMe: vi.fn() };
  const adminService = { getMyRoleChangeRequest: vi.fn(), requestTravelManagerRole: vi.fn() };
  const subscriptionService = { listMine: vi.fn(), cancel: vi.fn() };
  const checkoutPaymentService = { create: vi.fn() };
  const checkoutRedirectService = { go: vi.fn() };
  const payoutService = { getPaypalEmail: vi.fn(), updatePaypalEmail: vi.fn() };
  const feedbackService = { getMyFeedback: vi.fn() };
  const reportService = { getMyReports: vi.fn() };
  const pending: TravelSubscription = {
    id: 'submission-current',
    travelId: 'travel-current',
    travelTitle: 'Atlas Escape',
    travelerId: 'traveler-1',
    status: 'PENDING_PAYMENT',
    amount: 800,
    currency: 'MAD',
    expiresAt: '2026-07-01T12:15:00Z',
    createdAt: '2026-06-01T12:00:00Z',
    confirmedAt: null,
    cancelledAt: null,
  };
  const history: TravelSubscription = {
    ...pending,
    id: 'submission-old',
    travelId: 'travel-old',
    travelTitle: 'City Weekend',
    status: 'EXPIRED',
    expiresAt: null,
    createdAt: '2026-05-01T12:00:00Z',
  };

  beforeEach(async () => {
    authService.getMe.mockReset().mockReturnValue(of({
      id: 'traveler-1',
      username: 'Taylor',
      email: 'taylor@example.com',
      role: 'TRAVEL_MANAGER',
      lastName: 'Traveler',
      phone: '555-0100',
      enabled: true,
    }));
    subscriptionService.listMine.mockReset().mockReturnValue(of([history, pending]));
    subscriptionService.cancel.mockReset().mockReturnValue(of({
      ...pending,
      status: 'CANCELLED',
      cancelledAt: '2026-06-15T12:00:00Z',
    }));
    checkoutPaymentService.create.mockReset().mockReturnValue(of({
      id: 'payment-1', subscriptionId: pending.id, provider: PaymentProvider.PAYPAL,
      method: CheckoutPaymentMethod.PAYPAL, status: 'CREATED', amount: 800, currency: 'MAD',
      providerOrderId: 'order-1', failureReason: null, createdAt: '2026-06-01T12:00:00Z',
      completedAt: null, approveUrl: 'https://paypal.test/checkoutnow?token=order-1',
    }));
    checkoutRedirectService.go.mockReset();
    payoutService.getPaypalEmail.mockReset().mockReturnValue(of({
      userId: 'traveler-1', paypalEmail: 'manager@example.com',
    }));
    payoutService.updatePaypalEmail.mockReset().mockImplementation((email: string) => of({
      userId: 'traveler-1', paypalEmail: email,
    }));
    adminService.getMyRoleChangeRequest.mockReset().mockReturnValue(of(null));
    adminService.requestTravelManagerRole.mockReset().mockReturnValue(of({
      id: 'role-request-1', travelerId: 'traveler-1', firstName: 'Taylor', lastName: 'Traveler',
      email: 'taylor@example.com', status: 'PENDING', createdAt: '2026-06-01T12:00:00Z', reviewedAt: null,
    }));
    feedbackService.getMyFeedback.mockReset().mockReturnValue(of([]));
    reportService.getMyReports.mockReset().mockReturnValue(of([]));

    await TestBed.configureTestingModule({
      imports: [Profile],
      providers: [
        provideRouter([]),
        { provide: AdminService, useValue: adminService },
        { provide: AuthService, useValue: authService },
        { provide: SubscriptionService, useValue: subscriptionService },
        { provide: CheckoutPaymentService, useValue: checkoutPaymentService },
        { provide: CheckoutRedirectService, useValue: checkoutRedirectService },
        { provide: ManagerPayoutService, useValue: payoutService },
        { provide: FeedbackService, useValue: feedbackService },
        { provide: ReportService, useValue: reportService },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(Profile);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  });

  it('shows user details, the traveler-manager role, current submission and history', () => {
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Taylor Traveler');
    expect(text).toContain('Traveler manager');
    expect(text).toContain('taylor@example.com');
    expect(text).toContain('Atlas Escape');
    expect(text).toContain('City Weekend');
    expect(fixture.componentInstance.currentSubmission()?.id).toBe(pending.id);
  });

  it('loads and saves the travel manager PayPal payout account', () => {
    const element = fixture.nativeElement as HTMLElement;
    expect(payoutService.getPaypalEmail).toHaveBeenCalledOnce();
    expect(element.textContent).toContain('PayPal payout account');

    const emailInput = element.querySelector<HTMLInputElement>('#paypal-email');
    expect(emailInput?.value).toBe('manager@example.com');

    emailInput!.value = 'payments@example.com';
    emailInput!.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    element.querySelector<HTMLButtonElement>('.payout-button')?.click();
    fixture.detectChanges();

    expect(payoutService.updatePaypalEmail).toHaveBeenCalledWith('payments@example.com');
    expect(element.textContent).toContain('Your PayPal payout account has been saved.');
  });

  it('creates a PayPal checkout for a pending submission without marking it paid', () => {
    const element = fixture.nativeElement as HTMLElement;
    const paymentButton = element.querySelector<HTMLButtonElement>('.payment-button');

    expect(paymentButton?.textContent).toContain('Continue to payment');
    paymentButton?.click();
    fixture.detectChanges();

    expect(element.textContent).toContain('Credit or debit card');
    element.querySelector<HTMLButtonElement>('.method-option:first-child')?.click();
    fixture.detectChanges();

    expect(checkoutPaymentService.create).toHaveBeenCalledWith({
      subscriptionId: pending.id,
      method: CheckoutPaymentMethod.PAYPAL,
      provider: PaymentProvider.PAYPAL,
    });
    expect(checkoutRedirectService.go).toHaveBeenCalledWith('https://paypal.test/checkoutnow?token=order-1');
    expect(fixture.componentInstance.currentSubmission()?.status).toBe('PENDING_PAYMENT');
  });

  it('sends the card method when the traveler selects credit or debit card', () => {
    const element = fixture.nativeElement as HTMLElement;
    element.querySelector<HTMLButtonElement>('.payment-button')?.click();
    fixture.detectChanges();
    element.querySelector<HTMLButtonElement>('.method-option:nth-child(2)')?.click();
    fixture.detectChanges();

    expect(checkoutPaymentService.create).toHaveBeenCalledWith({
      subscriptionId: pending.id,
      method: CheckoutPaymentMethod.CARD,
      provider: PaymentProvider.PAYPAL,
    });
  });

  it('shows the payment service error when checkout creation fails', () => {
    checkoutPaymentService.create.mockReturnValue(throwError(() => new HttpErrorResponse({
      status: 429,
      error: { message: 'This payment method is currently unavailable' },
    })));
    const element = fixture.nativeElement as HTMLElement;
    element.querySelector<HTMLButtonElement>('.payment-button')?.click();
    fixture.detectChanges();
    element.querySelector<HTMLButtonElement>('.method-option:first-child')?.click();
    fixture.detectChanges();

    expect(element.textContent).toContain('This payment method is currently unavailable');
  });

  it('shows a fallback when payment creation returns no approval URL', () => {
    checkoutPaymentService.create.mockReturnValue(of({
      id: 'payment-2', subscriptionId: pending.id, provider: PaymentProvider.PAYPAL,
      method: CheckoutPaymentMethod.PAYPAL, status: 'CREATED', amount: 800, currency: 'MAD',
      providerOrderId: null, failureReason: null, createdAt: pending.createdAt,
      completedAt: null, approveUrl: null,
    }));
    const element = fixture.nativeElement as HTMLElement;
    element.querySelector<HTMLButtonElement>('.payment-button')?.click();
    fixture.detectChanges();
    element.querySelector<HTMLButtonElement>('.method-option:first-child')?.click();
    fixture.detectChanges();

    expect(element.textContent).toContain('PayPal did not return a checkout link');
  });

  it('handles payment network, authorization, rate-limit, and provider errors', () => {
    const errors = [
      [new HttpErrorResponse({ status: 0 }), 'Payment service is unreachable'],
      [new HttpErrorResponse({ status: 401 }), 'Your session may have expired'],
      [new HttpErrorResponse({ status: 429 }), 'Please wait before starting another payment'],
      [new HttpErrorResponse({ status: 503 }), 'The payment service is temporarily unavailable'],
    ] as const;
    checkoutPaymentService.create.mockReset();
    for (const [error] of errors) {
      checkoutPaymentService.create.mockReturnValueOnce(throwError(() => error));
    }

    const element = fixture.nativeElement as HTMLElement;
    element.querySelector<HTMLButtonElement>('.payment-button')?.click();
    fixture.detectChanges();

    for (const [, expected] of errors) {
      element.querySelector<HTMLButtonElement>('.method-option:first-child')?.click();
      fixture.detectChanges();
      expect(element.textContent).toContain(expected);
    }
  });

  it('does not show the payment action for a confirmed submission', () => {
    subscriptionService.listMine.mockReturnValue(of([{ ...pending, status: 'CONFIRMED' }]));
    const confirmedFixture = TestBed.createComponent(Profile);
    confirmedFixture.detectChanges();

    expect((confirmedFixture.nativeElement as HTMLElement)
      .querySelector('.payment-button')).toBeNull();
    expect((confirmedFixture.nativeElement as HTMLElement).textContent)
      .toContain('Your payment is complete and your place is confirmed.');
  });

  it('submits a travel manager request from the profile', () => {
    authService.getMe.mockReturnValue(of({
      id: 'traveler-1', username: 'Taylor', email: 'taylor@example.com', role: 'TRAVELER',
      lastName: 'Traveler', phone: '555-0100', enabled: true,
    }));
    adminService.getMyRoleChangeRequest.mockReturnValue(of(null));
    const travelerFixture = TestBed.createComponent(Profile);
    travelerFixture.detectChanges();
    (travelerFixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('.manager-button')?.click();
    travelerFixture.detectChanges();

    expect(adminService.requestTravelManagerRole).toHaveBeenCalledOnce();
    expect(travelerFixture.componentInstance.roleRequest()?.status).toBe('PENDING');
    expect(travelerFixture.nativeElement.textContent).toContain('Your request has been sent to the admin.');
  });

  it('cancels the current submission and updates it in the history list', () => {
    const cancelButton = (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('.cancel-button');
    expect(cancelButton).toBeTruthy();
    cancelButton?.click();
    fixture.detectChanges();
    (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('.confirm-button')?.click();
    fixture.detectChanges();

    expect(subscriptionService.cancel).toHaveBeenCalledWith(pending.id);
    expect(fixture.componentInstance.currentSubmission()).toBeNull();
    expect(fixture.componentInstance.subscriptions().find((item) => item.id === pending.id)?.status)
      .toBe('CANCELLED');
  });

  it('surfaces profile and submission load failures without crashing', () => {
    authService.getMe.mockReturnValue(throwError(() => new Error('profile unavailable')));
    subscriptionService.listMine.mockReturnValue(throwError(() => new Error('service unavailable')));

    const errorFixture = TestBed.createComponent(Profile);
    errorFixture.detectChanges();

    const text = (errorFixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('We could not load your profile');
    expect(text).toContain('We could not load your travel submissions');
    expect(errorFixture.componentInstance.displayName()).toBe('');
    expect(errorFixture.componentInstance.roleLabel()).toBe('User');
  });

  it('shows cancellation failures and formats all submission statuses', () => {
    subscriptionService.cancel.mockReturnValue(throwError(() => new Error('cancel unavailable')));
    (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('.cancel-button')?.click();
    fixture.detectChanges();
    (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('.confirm-button')?.click();
    fixture.detectChanges();

    expect(fixture.componentInstance.cancelError()).toContain('We could not cancel this submission');
    expect(fixture.componentInstance.cancellingId()).toBeNull();
    expect(fixture.componentInstance.statusLabel('PENDING_PAYMENT')).toBe('Awaiting payment');
    expect(fixture.componentInstance.statusLabel('CONFIRMED')).toBe('Confirmed');
    expect(fixture.componentInstance.statusLabel('CANCELLED')).toBe('Cancelled');
    expect(fixture.componentInstance.statusLabel('EXPIRED')).toBe('Expired');
  });

  it('does not cancel a submission when the confirmation is dismissed', () => {
    (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('.cancel-button')?.click();
    fixture.detectChanges();
    (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('.confirm-actions .cancel-button')?.click();

    expect(subscriptionService.cancel).not.toHaveBeenCalled();
    expect(fixture.componentInstance.currentSubmission()?.id).toBe(pending.id);
  });

  it('shows an empty state and traveler role when the user has no submissions', () => {
    authService.getMe.mockReturnValue(of({
      id: 'traveler-1',
      username: 'Taylor',
      email: 'taylor@example.com',
      role: 'TRAVELER',
      lastName: null,
      phone: null,
      enabled: true,
    }));
    subscriptionService.listMine.mockReturnValue(of([]));

    const emptyFixture = TestBed.createComponent(Profile);
    emptyFixture.detectChanges();
    const text = (emptyFixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Traveler');
    expect(text).toContain('No current submission');
    expect(text).toContain('Your travel submissions will appear here.');
  });
});
