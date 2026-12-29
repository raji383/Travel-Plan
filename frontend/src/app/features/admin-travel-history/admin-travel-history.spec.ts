import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';

import { AdminAnalyticsService } from '../../core/services/admin-analytics.service';
import { AdminService } from '../../core/services/admin.service';
import { FeedbackService } from '../../core/services/feedback.service';
import { SubscriptionService } from '../../core/services/subscription.service';
import { TravelService } from '../../core/services/travel-service';
import { AdminTravelHistory } from './admin-travel-history';

describe('AdminTravelHistory', () => {
  let fixture: ComponentFixture<AdminTravelHistory>;
  let component: AdminTravelHistory;
  const analytics = { getOverview: vi.fn() };
  const admin = { getAllUsers: vi.fn() };
  const feedback = { getAdminFeedback: vi.fn() };
  const subscriptions = { listForTravel: vi.fn() };
  const travels = { search: vi.fn(), getTravelById: vi.fn() };

  beforeEach(async () => {
    analytics.getOverview.mockReset().mockReturnValue(of({
      transactions: [{ id: 'tx-1', travelId: 'travel-1', amount: 100, currency: 'MAD', status: 'COMPLETED', createdAt: '2026-01-01T00:00:00Z', completedAt: null, refundedAt: null }],
      earnings: [{ id: 'e-1', managerId: 'manager-1', travelId: 'travel-1', grossAmount: 120, commission: 20, netAmount: 100, currency: 'MAD', status: 'PAID', createdAt: '2026-01-01T00:00:00Z' }],
      payouts: [],
    }));
    admin.getAllUsers.mockReset().mockReturnValue(of([{ id: 'manager-1', username: 'Alice', role: 'TRAVEL_MANAGER', firstName: 'Alice', lastName: 'One', email: 'a@example.com' }]));
    feedback.getAdminFeedback.mockReset().mockReturnValue(of([{ id: 'fb-1', travelId: 'travel-1', subscriptionId: 'sub-1', travelerId: 'traveler-1', rating: 5, comment: 'Excellent', createdAt: '2026-01-02T00:00:00Z', updatedAt: '2026-01-02T00:00:00Z' }]));
    subscriptions.listForTravel.mockReset().mockReturnValue(of([{ id: 'sub-1', travelId: 'travel-1', travelerId: 'traveler-1', travelerName: 'Sam', status: 'CONFIRMED', amount: 100, currency: 'MAD', createdAt: '2026-01-01T00:00:00Z' }]));
    travels.search.mockReset().mockReturnValue(of({ content: [{ id: 'travel-1', title: 'Atlas', startDate: '2026-02-01', endDate: '2026-02-05', basePrice: 100, discountPercent: 0, status: 'PUBLISHED', destinationCount: 1, mediaUrl: null }], totalPages: 1 }));
    travels.getTravelById.mockReset().mockReturnValue(of({ id: 'travel-1', title: 'Atlas', startDate: '2026-02-01', endDate: '2026-02-05', status: 'PUBLISHED', createdBy: 'manager-1', destinations: [{ city: 'Marrakesh', country: 'Morocco' }] }));

    await TestBed.configureTestingModule({
      imports: [AdminTravelHistory],
      providers: [
        provideRouter([]),
        { provide: AdminAnalyticsService, useValue: analytics },
        { provide: AdminService, useValue: admin },
        { provide: FeedbackService, useValue: feedback },
        { provide: SubscriptionService, useValue: subscriptions },
        { provide: TravelService, useValue: travels },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(AdminTravelHistory);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('loads travel history and exposes filtered computed values', () => {
    expect(component['travels']()).toHaveLength(1);
    expect(component['destinations']()).toEqual(['Marrakesh, Morocco']);
    expect(component['currencies']()).toEqual(['MAD']);
    expect(component['filteredTravels']()).toHaveLength(1);
    expect(component['revenue'](component['travels']()[0])).toBe(120);
    expect(component['destinationsText'](component['travels']()[0])).toBe('Marrakesh, Morocco');
    expect(component['statusClass']('PUBLISHED')).toBe('published');
  });

  it('applies filters and resets them', () => {
    component['statusFilter'].set('CANCELLED');
    expect(component['filteredTravels']()).toHaveLength(0);
    component['statusFilter'].set('PUBLISHED');
    component['managerFilter'].set('manager-1');
    component['destinationFilter'].set('Marrakesh, Morocco');
    component['fromDate'].set('2026-01-01');
    component['toDate'].set('2026-12-31');
    component['minRevenue'].set(100);
    component['maxRevenue'].set(200);
    expect(component['filteredTravels']()).toHaveLength(1);

    component['resetFilters']();
    expect(component['statusFilter']()).toBe('');
    expect(component['managerFilter']()).toBe('');
    expect(component['minRevenue']()).toBeNull();
  });

  it('shows an error state when loading fails', () => {
    travels.search.mockReturnValue(throwError(() => new Error('failed')));
    const errorFixture = TestBed.createComponent(AdminTravelHistory);
    errorFixture.detectChanges();
    expect(errorFixture.componentInstance['error']()).toContain('could not load travel history');
  });
});
