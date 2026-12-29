import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';

import { AdminAnalyticsService } from '../../core/services/admin-analytics.service';
import { AdminService } from '../../core/services/admin.service';
import { FeedbackService } from '../../core/services/feedback.service';
import { ManagerService } from '../../core/services/manager.service';
import { SubscriptionService } from '../../core/services/subscription.service';
import { TravelService } from '../../core/services/travel-service';
import { AdminStatistics } from './admin-statistics';

describe('AdminStatistics', () => {
  let fixture: ComponentFixture<AdminStatistics>;
  let component: AdminStatistics;
  const analytics = { getOverview: vi.fn() };
  const admin = { getAllUsers: vi.fn() };
  const feedback = { getAdminFeedback: vi.fn() };
  const manager = { getStats: vi.fn() };
  const subscriptions = { listForTravel: vi.fn() };
  const travels = { search: vi.fn(), adminRankings: vi.fn() };

  beforeEach(async () => {
    analytics.getOverview.mockReset().mockReturnValue(of({
      transactions: [{ id: 'tx-1', travelId: 'travel-1', amount: 100, currency: 'MAD', status: 'COMPLETED', createdAt: '2026-12-01T00:00:00Z', completedAt: null, refundedAt: null }],
      earnings: [{ id: 'e-1', managerId: 'manager-1', travelId: 'travel-1', grossAmount: 120, commission: 20, netAmount: 100, currency: 'MAD', status: 'PAID', createdAt: '2026-12-01T00:00:00Z' }],
      payouts: [],
    }));
    admin.getAllUsers.mockReset().mockReturnValue(of([
      { id: 'manager-1', username: 'Alice', role: 'TRAVEL_MANAGER' },
      { id: 'traveler-1', username: 'Sam', role: 'TRAVELER' },
    ]));
    feedback.getAdminFeedback.mockReset().mockReturnValue(of([
      { id: 'fb-1', travelId: 'travel-1', subscriptionId: 'sub-1', travelerId: 'traveler-1', rating: 5, comment: 'Great', createdAt: '2026-12-02T00:00:00Z', updatedAt: '2026-12-02T00:00:00Z' },
    ]));
    manager.getStats.mockReset().mockReturnValue(of({ publishedTravels: 1, completedTravels: 1, travelersServed: 4, organizedTravels: 2, cancelledTravels: 0 }));
    subscriptions.listForTravel.mockReset().mockReturnValue(of([{ id: 'sub-1', travelId: 'travel-1', status: 'CONFIRMED', amount: 100, currency: 'MAD', createdAt: '2026-12-01T00:00:00Z' }]));
    travels.search.mockReset().mockReturnValue(of({ content: [{ id: 'travel-1', title: 'Atlas', startDate: '2026-12-01', endDate: '2026-12-05', status: 'PUBLISHED' }], totalPages: 1 }));
    travels.adminRankings.mockReset().mockReturnValue(of([{ travelId: 'travel-1', title: 'Atlas', status: 'PUBLISHED', confirmedSubscribers: 1, capacity: 10, occupancyRate: 10, rankingScore: 90 }]));

    await TestBed.configureTestingModule({
      imports: [AdminStatistics],
      providers: [
        provideRouter([]),
        { provide: AdminAnalyticsService, useValue: analytics },
        { provide: AdminService, useValue: admin },
        { provide: FeedbackService, useValue: feedback },
        { provide: ManagerService, useValue: manager },
        { provide: SubscriptionService, useValue: subscriptions },
        { provide: TravelService, useValue: travels },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(AdminStatistics);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('loads the platform overview and calculates rankings', () => {
    expect(component['loading']()).toBe(false);
    expect(component['users']()).toHaveLength(2);
    expect(component['travels']()).toHaveLength(1);
    expect(component['travelers']()).toBe(1);
    expect(component['managers']()).toBe(1);
    expect(component['confirmedSubscriptions']()).toBe(1);
    expect(component['publishedTravels']()).toBe(1);
    expect(component['grossPaymentVolume']()[0].amount).toBe(120);
    expect(component['platformRevenue']()[0].amount).toBe(20);
    expect(component['totalManagerEarnings']()[0].amount).toBe(100);
    expect(component['managerRanking']()[0].managerId).toBe('manager-1');
    expect(component['travelRanking']()[0].selectedRevenue).toBe(120);
  });

  it('filters and formats computed values', () => {
    expect(component['averageRating']()).toBe(5);
    expect(component['topBySubscriptions']()).toHaveLength(1);
    expect(component['topByRevenue']()).toHaveLength(1);
    expect(component['paymentStatuses']).toBeDefined();
    expect(component['recentTransactions']()).toHaveLength(1);
    expect(component['monthlyTrend']()).toHaveLength(12);
    expect(component['money'](100, 'MAD')).toContain('100');
    expect(component['amountText']([])).toBe('—');
    expect(component['statusClass']('COMPLETED')).toBe('completed');
    expect(component['travelTitle']('travel-1')).toBe('Atlas');
  });

  it('covers empty, reversed, cancelled and alternate-currency branches', () => {
    component['payments'].set({
      transactions: [
        { id: 'tx-2', travelId: 'travel-1', amount: 50, currency: 'EUR', status: 'REFUNDED', createdAt: '2020-01-01T00:00:00Z', completedAt: null, refundedAt: '2020-02-01T00:00:00Z' },
      ],
      earnings: [
        { id: 'e-2', managerId: 'manager-1', travelId: 'travel-1', grossAmount: 500, commission: 50, netAmount: 450, currency: 'EUR', status: 'PAID', createdAt: '2026-12-10T00:00:00Z' },
        { id: 'e-3', managerId: 'manager-1', travelId: 'travel-1', grossAmount: 300, commission: 30, netAmount: 270, currency: 'EUR', status: 'REVERSED', createdAt: '2026-12-11T00:00:00Z' },
      ],
      payouts: [],
    });
    component['users'].set([{ id: 'manager-1', username: 'Alice', role: 'TRAVEL_MANAGER', email: 'alice@example.com', lastName: 'Smith' }]);
    component['selectedCurrency'].set('EUR');
    component['travels'].set([{ travel: { id: 'travel-1', title: 'Atlas', startDate: '2026-12-01', endDate: '2026-12-05', status: 'CANCELLED' } as never, subscriptions: [
      { id: 'sub-1', travelId: 'travel-1', status: 'CONFIRMED', amount: 100, currency: 'EUR', createdAt: '2026-12-01T00:00:00Z' },
      { id: 'sub-2', travelId: 'travel-1', status: 'CANCELLED', amount: 100, currency: 'EUR', createdAt: '2026-12-02T00:00:00Z' },
    ] as never }]);
    component['feedback'].set([]);

    expect(component['currencies']()).toEqual(['EUR']);
    expect(component['grossPaymentVolume']()[0].amount).toBe(500);
    expect(component['platformRevenue']()[0].amount).toBe(50);
    expect(component['totalRefunds']()[0].amount).toBe(50);
    expect(component['totalManagerEarnings']()[0].amount).toBe(450);
    expect(component['pendingPayouts']()[0].amount).toBe(0);
    expect(component['cancelledTravels']()).toBe(1);
    expect(component['cancelledSubscriptions']()).toBe(1);
    expect(component['paymentStatuses']()[0][0]).toBe('REFUNDED');
    expect(component['historicalTravels']()).toHaveLength(1);
    expect(component['managerRanking']()[0].averageRating).toBe(0);
    expect(component['monthIndex']('2026-12-15T00:00:00Z', new Date())).toBeGreaterThanOrEqual(-1);
    expect(component['money'](10, 'NOT_A_CURRENCY')).toContain('NOT_A_CURRENCY');
  });

  it('shows an error and falls back when nested requests fail', () => {
    travels.search.mockReturnValue(throwError(() => new Error('failed')));
    const errorFixture = TestBed.createComponent(AdminStatistics);
    errorFixture.detectChanges();
    expect(errorFixture.componentInstance['error']()).toContain('could not load the platform overview');

    travels.search.mockReturnValue(of({ content: [{ id: 'travel-1', title: 'Atlas', startDate: '2026-12-01', endDate: '2026-12-05', status: 'PUBLISHED' }], totalPages: 1 }));
    manager.getStats.mockReturnValue(throwError(() => new Error('missing')));
    subscriptions.listForTravel.mockReturnValue(throwError(() => new Error('missing')));
    const fallbackFixture = TestBed.createComponent(AdminStatistics);
    fallbackFixture.detectChanges();
    expect(fallbackFixture.componentInstance['travels']()[0].subscriptions).toEqual([]);
  });
});
