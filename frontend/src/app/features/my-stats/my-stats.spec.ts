import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';

import { CheckoutPaymentService } from '../../core/services/checkout-payment.service';
import { ReportService } from '../../core/services/report.service';
import { SubscriptionService } from '../../core/services/subscription.service';
import { TravelService } from '../../core/services/travel-service';
import { CheckoutPayment, CheckoutPaymentMethod, PaymentProvider } from '../../shared/models/payment';
import { Report } from '../../shared/models/report';
import { MyStats } from './my-stats';

describe('MyStats', () => {
  let fixture: ComponentFixture<MyStats>;
  const subscriptionService = { listMine: vi.fn(), statsMine: vi.fn() };
  const paymentService = { listMine: vi.fn() };
  const reportService = { getMyReports: vi.fn() };
  const travelService = { getTravelById: vi.fn() };

  beforeEach(async () => {
    subscriptionService.listMine.mockReset().mockReturnValue(of([]));
    subscriptionService.statsMine.mockReset().mockReturnValue(of({ pastTrips: 0, cancellations: 0 }));
    paymentService.listMine.mockReset().mockReturnValue(of([]));
    reportService.getMyReports.mockReset().mockReturnValue(of([]));
    travelService.getTravelById.mockReset().mockReturnValue(of(null));
    await TestBed.configureTestingModule({
      imports: [MyStats],
      providers: [
        { provide: SubscriptionService, useValue: subscriptionService },
        { provide: CheckoutPaymentService, useValue: paymentService },
        { provide: ReportService, useValue: reportService },
        { provide: TravelService, useValue: travelService },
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

  it('calculates the preferred method from successful payment history', () => {
    const payment = (method: CheckoutPaymentMethod, status: CheckoutPayment['status'], createdAt: string): CheckoutPayment => ({
      id: `${method}-${status}-${createdAt}`,
      subscriptionId: 'subscription-1',
      provider: PaymentProvider.PAYPAL,
      method,
      status,
      amount: 100,
      currency: 'MAD',
      providerOrderId: null,
      failureReason: null,
      createdAt,
      completedAt: status === 'SUCCEEDED' ? createdAt : null,
      approveUrl: null,
    });
    fixture.componentInstance.payments.set([
      payment(CheckoutPaymentMethod.CARD, 'SUCCEEDED', '2026-01-01T10:00:00Z'),
      payment(CheckoutPaymentMethod.CARD, 'SUCCEEDED', '2026-01-02T10:00:00Z'),
      payment(CheckoutPaymentMethod.PAYPAL, 'SUCCEEDED', '2026-01-03T10:00:00Z'),
      payment(CheckoutPaymentMethod.PAYPAL, 'FAILED', '2026-01-04T10:00:00Z'),
    ]);

    expect(fixture.componentInstance.preferredPaymentMethod()).toBe(CheckoutPaymentMethod.CARD);
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Preferred payment method');
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('CARD');
  });

  it('counts submitted, pending and resolved reports from personal report history', () => {
    const report = (id: string, status: Report['status']): Report => ({
      id,
      reporterId: 'traveler-1',
      targetType: 'TRAVEL',
      targetId: 'travel-1',
      description: 'Test report',
      status,
      adminNote: null,
      reviewedBy: null,
      createdAt: '2026-01-01T10:00:00Z',
      updatedAt: '2026-01-01T10:00:00Z',
    });
    fixture.componentInstance.reports.set([
      report('r1', 'PENDING'),
      report('r2', 'REVIEWED'),
      report('r3', 'RESOLVED'),
      report('r4', 'REJECTED'),
    ]);
    fixture.detectChanges();

    expect(fixture.componentInstance.submittedReportCount()).toBe(4);
    expect(fixture.componentInstance.pendingReportCount()).toBe(2);
    expect(fixture.componentInstance.resolvedReportCount()).toBe(2);
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Total submitted reports');
    expect(text).toContain('Pending reports');
    expect(text).toContain('Resolved reports');
  });

  it('calculates populated travel, payment and transport branches', () => {
    const now = new Date();
    const past = new Date(now.getFullYear(), now.getMonth() - 1, 10).toISOString().slice(0, 10);
    const future = new Date(now.getFullYear(), now.getMonth() + 1, 10).toISOString().slice(0, 10);
    fixture.componentInstance.subscriptions.set([
      { id: 'confirmed-1', travelId: 'travel-1', travelTitle: 'Atlas', travelerId: 'traveler-1', status: 'CONFIRMED', amount: 100, currency: 'MAD', expiresAt: null, createdAt: '2026-01-01T00:00:00Z', confirmedAt: '2026-01-01T00:00:00Z', cancelledAt: null, travelStartDate: future, travelEndDate: future, travelStatus: 'PUBLISHED' },
      { id: 'cancelled-1', travelId: 'travel-2', travelTitle: 'Old', travelerId: 'traveler-1', status: 'CANCELLED', amount: 50, currency: 'MAD', expiresAt: null, createdAt: '2025-01-01T00:00:00Z', confirmedAt: null, cancelledAt: '2025-01-02T00:00:00Z', travelStartDate: past, travelEndDate: past, travelStatus: 'ARCHIVED' },
    ]);
    fixture.componentInstance.payments.set([
      { id: 'p1', subscriptionId: 'confirmed-1', provider: 'STRIPE', method: 'CARD', status: 'SUCCEEDED', amount: 100, currency: 'MAD', providerOrderId: null, failureReason: null, createdAt: now.toISOString(), completedAt: now.toISOString(), approveUrl: null },
      { id: 'p2', subscriptionId: 'confirmed-1', provider: 'STRIPE', method: 'CARD', status: 'REFUNDED', amount: 20, currency: 'MAD', providerOrderId: null, failureReason: null, createdAt: now.toISOString(), completedAt: now.toISOString(), approveUrl: null },
    ] as never);
    fixture.componentInstance.travelerStats.set({ pastTrips: 0, cancellations: 1 });
    fixture.componentInstance.travelDetails.set({
      'travel-1': { id: 'travel-1', transportations: [{ type: 'BUS' }] },
    } as never);

    expect(fixture.componentInstance.confirmedCount()).toBe(1);
    expect(fixture.componentInstance.cancelledCount()).toBe(1);
    expect(fixture.componentInstance.completedCount()).toBe(0);
    expect(fixture.componentInstance.upcomingCount()).toBe(1);
    expect(fixture.componentInstance.completedTripsCount()).toBe(0);
    expect(fixture.componentInstance.spending()[0].amount).toBe(100);
    expect(fixture.componentInstance.refunds()[0].amount).toBe(20);
    expect(fixture.componentInstance.netSpending()[0].amount).toBe(80);
    expect(fixture.componentInstance.averageCost()[0].amount).toBe(100);
    expect(fixture.componentInstance.transportCounts()).toEqual([['BUS', 1]]);
    expect(fixture.componentInstance.currencies()).toEqual(['MAD']);
    expect(fixture.componentInstance.monthlySpend()).toHaveLength(6);
    expect(fixture.componentInstance.maxFor('MAD')).toBeGreaterThanOrEqual(0);
    expect(fixture.componentInstance.paymentFor('confirmed-1')?.id).toBe('p1');
    expect(fixture.componentInstance.statusLabel('UNKNOWN')).toBe('UNKNOWN');
    expect(fixture.componentInstance.money(100, 'NOT_A_CURRENCY')).toContain('NOT_A_CURRENCY');
  });

  it('uses subscription travel dates without requesting private archived travel details', () => {
    subscriptionService.listMine.mockReturnValue(of([{
      id: 'subscription-1',
      travelId: 'archived-travel',
      travelTitle: 'Past trip',
      travelerId: 'traveler-1',
      status: 'CONFIRMED',
      amount: 100,
      currency: 'MAD',
      expiresAt: null,
      createdAt: '2025-01-01T00:00:00Z',
      confirmedAt: '2025-01-02T00:00:00Z',
      cancelledAt: null,
      travelStartDate: '2025-01-10',
      travelEndDate: '2025-01-15',
      travelStatus: 'ARCHIVED',
    }]));
    const historyFixture = TestBed.createComponent(MyStats);
    historyFixture.detectChanges();

    expect(historyFixture.componentInstance.completedCount()).toBe(1);
    expect(travelService.getTravelById).not.toHaveBeenCalled();
  });
});
