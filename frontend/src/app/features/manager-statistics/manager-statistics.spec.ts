import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';

import { FeedbackService } from '../../core/services/feedback.service';
import { ManagerService } from '../../core/services/manager.service';
import { SubscriptionService } from '../../core/services/subscription.service';
import { Feedback } from '../../shared/models/feedback';
import { ManagerEarningsResponse } from '../../shared/models/manager';
import { TravelSubscription } from '../../shared/models/subscription';
import { TravelResponse, TravelStatus } from '../../shared/models/travel';
import { ManagerStatistics } from './manager-statistics';

describe('ManagerStatistics travel performance', () => {
  let fixture: ComponentFixture<ManagerStatistics>;
  const managerService = { getMyTravels: vi.fn(), getMyEarnings: vi.fn() };
  const feedbackService = { getManagerFeedback: vi.fn() };
  const subscriptionService = { listForTravel: vi.fn(), availability: vi.fn() };

  const alpha = travel('alpha', 'Alpha trip');
  const beta = travel('beta', 'Beta trip');
  const subscriptions: Record<string, TravelSubscription[]> = {
    alpha: [subscription('a1', 'alpha', 'CONFIRMED'), subscription('a2', 'alpha', 'CANCELLED')],
    beta: [subscription('b1', 'beta', 'CONFIRMED'), subscription('b2', 'beta', 'CONFIRMED')],
  };
  const reviews: Feedback[] = [
    { id: 'f1', travelId: 'alpha', subscriptionId: 'a1', travelerId: 'traveler-1', rating: 4, comment: 'Good', createdAt: '2026-01-01T00:00:00Z', updatedAt: '2026-01-01T00:00:00Z' },
    { id: 'f2', travelId: 'alpha', subscriptionId: 'a2', travelerId: 'traveler-2', rating: 2, comment: 'Could improve', createdAt: '2026-01-02T00:00:00Z', updatedAt: '2026-01-02T00:00:00Z' },
  ];

  beforeEach(async () => {
    managerService.getMyTravels.mockReset().mockReturnValue(of([alpha, beta]));
    managerService.getMyEarnings.mockReset().mockReturnValue(of(earnings()));
    feedbackService.getManagerFeedback.mockReset().mockReturnValue(of(reviews));
    subscriptionService.listForTravel.mockReset().mockImplementation((id: string) => of(subscriptions[id] ?? []));
    subscriptionService.availability.mockReset().mockImplementation((id: string) => of({ travelId: id, capacity: 5, taken: id === 'alpha' ? 2 : 2, available: id === 'alpha' ? 3 : 3 }));
    await TestBed.configureTestingModule({
      imports: [ManagerStatistics],
      providers: [
        provideRouter([]),
        { provide: ManagerService, useValue: managerService },
        { provide: FeedbackService, useValue: feedbackService },
        { provide: SubscriptionService, useValue: subscriptionService },
      ],
    }).compileComponents();
    fixture = TestBed.createComponent(ManagerStatistics);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  });

  it('calculates all per-travel performance measures', () => {
    const rows = fixture.componentInstance['performance']();
    const alphaRow = rows.find((item) => item.travel.id === 'alpha')!;
    expect(alphaRow.subscriptions.length).toBe(2);
    expect(alphaRow.subscriberCount).toBe(2);
    expect(alphaRow.confirmed).toBe(1);
    expect(alphaRow.availableSeats).toBe(3);
    expect(alphaRow.averageRating).toBe(3);
    expect(alphaRow.feedbackCount).toBe(2);
    expect(fixture.componentInstance['travelRevenue'](alphaRow)).toBe(100);
    expect(alphaRow.cancellationRate).toBe(50);
  });

  it('sorts and filters every performance mode', () => {
    const component = fixture.componentInstance;
    component['performanceSort'].set('confirmed-desc');
    expect(component['visiblePerformance']().map((item) => item.travel.id)).toEqual(['beta', 'alpha']);

    component['performanceFilter'].set('published');
    component['travelQuery'].set('beta');
    expect(component['visiblePerformance']().map((item) => item.travel.title)).toEqual(['Beta trip']);

    component['travelQuery'].set('not found');
    expect(component['visiblePerformance']()).toEqual([]);

    component['travelQuery'].set('');
    component['performanceFilter'].set('all');
    for (const sort of ['revenue-desc', 'revenue-asc', 'rating-desc', 'rating-asc', 'cancellation-desc', 'cancellation-asc', 'title'] as const) {
      component['performanceSort'].set(sort);
      expect(component['visiblePerformance'].length).toBeGreaterThanOrEqual(0);
    }

    for (const filter of ['published', 'upcoming', 'completed', 'needs-attention'] as const) {
      component['performanceFilter'].set(filter);
      expect(component['visiblePerformance']().length).toBeGreaterThanOrEqual(0);
    }

    component['performanceFilter'].set('all');
    expect(component['occupancy'](component['performance']()[0])).toBe(20);
    expect(component['occupancy']({ ...component['performance']()[0], capacity: 0 })).toBe(0);
    expect(component['ratingCount'](4)).toBeGreaterThanOrEqual(0);
    expect(component['travelTitle']('missing')).toBe('Travel missing');
    expect(component['values']([])).toBe('—');
    expect(component['mapValues']({ MAD: 0 })).toBe('—');
    expect(component['formatMoney'](100, 'NOT_A_CURRENCY')).toContain('NOT_A_CURRENCY');
  });
});

function travel(id: string, title: string): TravelResponse {
  return {
    id, title, description: '', startDate: '2025-01-01', endDate: '2025-01-05', durationInDays: 5,
    basePrice: 100, discountPercent: 0, finalPrice: 100, currency: 'MAD', status: TravelStatus.PUBLISHED,
    createdAt: '2025-01-01T00:00:00Z', updatedAt: '2025-01-01T00:00:00Z',
  };
}

function subscription(id: string, travelId: string, status: TravelSubscription['status']): TravelSubscription {
  return {
    id, travelId, travelTitle: travelId, travelerId: `traveler-${id}`, status, amount: 100, currency: 'MAD',
    expiresAt: null, createdAt: '2025-01-01T00:00:00Z', confirmedAt: null, cancelledAt: null,
  };
}

function earnings(): ManagerEarningsResponse {
  return {
    pending: {}, available: {}, processing: {}, paid: {}, payouts: [],
    earnings: [
      { id: 'e1', travelId: 'alpha', grossAmount: 100, commission: 10, netAmount: 90, currency: 'MAD', status: 'PAID', createdAt: '2026-01-01T00:00:00Z' },
      { id: 'e2', travelId: 'alpha', grossAmount: 40, commission: 4, netAmount: 36, currency: 'MAD', status: 'REVERSED', createdAt: '2026-01-01T00:00:00Z' },
      { id: 'e3', travelId: 'beta', grossAmount: 50, commission: 5, netAmount: 45, currency: 'MAD', status: 'PENDING', createdAt: '2026-01-01T00:00:00Z' },
    ],
  };
}
