import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';

import { CheckoutPaymentService } from '../../core/services/checkout-payment.service';
import { SubscriptionService } from '../../core/services/subscription.service';
import { TravelService } from '../../core/services/travel-service';
import { MyStats } from './my-stats';

describe('MyStats', () => {
  let fixture: ComponentFixture<MyStats>;
  const subscriptionService = { listMine: vi.fn() };
  const paymentService = { listMine: vi.fn() };

  beforeEach(async () => {
    subscriptionService.listMine.mockReset().mockReturnValue(of([]));
    paymentService.listMine.mockReset().mockReturnValue(of([]));
    await TestBed.configureTestingModule({
      imports: [MyStats],
      providers: [
        { provide: SubscriptionService, useValue: subscriptionService },
        { provide: CheckoutPaymentService, useValue: paymentService },
        { provide: TravelService, useValue: { getTravelById: vi.fn() } },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(MyStats);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  });

  it('shows the travel and payment dashboard', () => {
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('My dashboard');
    expect(text).toContain('Total travels');
    expect(text).toContain('Total spent');
    expect(text).toContain('Travel and payment history');
  });

  it('shows a retry message when subscriptions fail to load', () => {
    subscriptionService.listMine.mockReturnValue(throwError(() => new Error('unavailable')));
    const failedFixture = TestBed.createComponent(MyStats);
    failedFixture.detectChanges();

    const text = (failedFixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('We could not load your dashboard');
  });

  it('shows a retry message when payments fail to load', () => {
    paymentService.listMine.mockReturnValue(throwError(() => new Error('unavailable')));
    const failedFixture = TestBed.createComponent(MyStats);
    failedFixture.detectChanges();

    const text = (failedFixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('We could not load your dashboard');
  });

  it('shows empty states when the traveler has no activity or captured payments', () => {
    subscriptionService.listMine.mockReturnValue(of([]));
    paymentService.listMine.mockReturnValue(of([]));
    const emptyFixture = TestBed.createComponent(MyStats);
    emptyFixture.detectChanges();

    const text = (emptyFixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('No travel activity yet');
    expect(text).toContain('Your monthly spending will appear after a successful payment');
  });
});
