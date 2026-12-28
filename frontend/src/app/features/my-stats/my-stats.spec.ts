import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';

import { CheckoutPaymentService } from '../../core/services/checkout-payment.service';
import { SubscriptionService } from '../../core/services/subscription.service';
import { MyStats } from './my-stats';

describe('MyStats', () => {
  let fixture: ComponentFixture<MyStats>;
  const subscriptionService = { statsMine: vi.fn() };
  const paymentService = { statsMine: vi.fn() };

  beforeEach(async () => {
    subscriptionService.statsMine.mockReset().mockReturnValue(of({ pastTrips: 3, cancellations: 1 }));
    paymentService.statsMine.mockReset().mockReturnValue(of({ preferredPaymentMethod: 'CARD' }));
    await TestBed.configureTestingModule({
      imports: [MyStats],
      providers: [
        { provide: SubscriptionService, useValue: subscriptionService },
        { provide: CheckoutPaymentService, useValue: paymentService },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(MyStats);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  });

  it('shows both services’ stats', () => {
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('My stats');
    expect(text).toContain('Past trips');
    expect(text).toContain('3');
    expect(text).toContain('Cancellations');
    expect(text).toContain('Credit or debit card');
    expect(text).not.toContain('Reports');
  });

  it('keeps payment stats visible when travel stats fail', () => {
    subscriptionService.statsMine.mockReturnValue(throwError(() => new Error('unavailable')));
    const failedFixture = TestBed.createComponent(MyStats);
    failedFixture.detectChanges();

    const text = (failedFixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('We could not load your travel stats');
    expect(text).toContain('Credit or debit card');
  });

  it('keeps travel stats visible when payment stats fail', () => {
    paymentService.statsMine.mockReturnValue(throwError(() => new Error('unavailable')));
    const failedFixture = TestBed.createComponent(MyStats);
    failedFixture.detectChanges();

    const text = (failedFixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Past trips');
    expect(text).toContain('We could not load your payment stats');
  });

  it('shows empty states when the traveler has no activity or captured payments', () => {
    subscriptionService.statsMine.mockReturnValue(of({ pastTrips: 0, cancellations: 0 }));
    paymentService.statsMine.mockReturnValue(of({ preferredPaymentMethod: null }));
    const emptyFixture = TestBed.createComponent(MyStats);
    emptyFixture.detectChanges();

    const text = (emptyFixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Your travel activity will appear here');
    expect(text).toContain('No captured payments yet');
  });
});
