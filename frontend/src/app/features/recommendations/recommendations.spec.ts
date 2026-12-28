import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Subject, of, throwError } from 'rxjs';
import { RecommendationService } from '../../core/services/recommendation-service';
import { PersonalizedRecommendation, TravelHistoryEntry } from '../../shared/models/recommendation';
import { Recommendations } from './recommendations';

describe('Recommendations', () => {
  let fixture: ComponentFixture<Recommendations>;
  let component: Recommendations;

  const recommendation: PersonalizedRecommendation = {
    travelId: 'travel-1',
    title: 'Discover Morocco',
    startDate: '2026-03-01',
    endDate: '2026-03-05',
    durationDays: 4,
    finalPrice: 1200,
    currency: 'USD',
    cities: ['Rabat', 'Rabat', 'Marrakech'],
    countries: ['Morocco'],
    activities: ['Museum', 'Hiking'],
    transportTypes: ['Bus'],
    score: 0.9,
    reasons: ['You enjoyed cultural trips'],
  };

  const historyEntries: TravelHistoryEntry[] = [
    {
      travelId: 'travel-2',
      subscriptionId: 'sub-1',
      title: 'Historic Trip',
      subscriptionStatus: 'CONFIRMED',
      confirmedAt: '2026-01-10',
      cancelledAt: null,
      startDate: '2026-02-01',
      endDate: '2026-02-02',
      rating: 4,
      comment: 'Wonderful experience',
    },
    {
      travelId: 'travel-3',
      subscriptionId: 'sub-2',
      title: 'Cancelled Trip',
      subscriptionStatus: 'CANCELLED',
      confirmedAt: null,
      cancelledAt: '2026-01-12',
      startDate: '2026-04-01',
      endDate: '2026-04-03',
      rating: null,
      comment: null,
    },
  ];

  const recommendationService = {
    getRecommendations: vi.fn(),
    getHistory: vi.fn(),
  };

  async function createComponent() {
    await TestBed.configureTestingModule({
      imports: [Recommendations],
      providers: [provideRouter([]), { provide: RecommendationService, useValue: recommendationService }],
    }).compileComponents();

    fixture = TestBed.createComponent(Recommendations);
    component = fixture.componentInstance;
  }

  beforeEach(() => {
    recommendationService.getRecommendations.mockReset();
    recommendationService.getHistory.mockReset();
  });

  it('loads recommendations on init and renders recommendation details', async () => {
    const recommendations$ = new Subject<PersonalizedRecommendation[]>();
    recommendationService.getRecommendations.mockReturnValue(recommendations$);
    await createComponent();

    expect(component.recommendationsLoading()).toBe(true);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Finding journeys');

    recommendations$.next([recommendation]);
    fixture.detectChanges();
    const content = fixture.nativeElement.textContent as string;
    expect(component.recommendationsLoading()).toBe(false);
    expect(recommendationService.getRecommendations).toHaveBeenCalledWith(10);
    expect(content).toContain('Discover Morocco');
    expect(content).toContain('Rabat · Marrakech · Morocco');
    expect(content).toContain('4 days');
    expect(content).toContain('Museum');
    expect(content).toContain('Hiking');
    expect(content).toContain('Bus');
    expect(content).toContain('You enjoyed cultural trips');
    expect(content).toContain('1 suggestions');
  });

  it('shows the empty state when no recommendations are returned', async () => {
    recommendationService.getRecommendations.mockReturnValue(of([]));
    await createComponent();
    fixture.detectChanges();

    const content = fixture.nativeElement.textContent as string;
    expect(content).toContain('More journeys are on the way');
    expect(fixture.nativeElement.querySelector('.empty-state')).not.toBeNull();
  });

  it('shows an error state and retries loading recommendations', async () => {
    recommendationService.getRecommendations
      .mockReturnValueOnce(throwError(() => new Error('boom')))
      .mockReturnValueOnce(of([recommendation]));
    await createComponent();
    fixture.detectChanges();

    expect(component.recommendationsError()).toContain('could not load your recommendations');
    expect(fixture.nativeElement.querySelector('[role="alert"]')).not.toBeNull();

    component.loadRecommendations();
    fixture.detectChanges();

    expect(component.recommendationsError()).toBe('');
    expect(component.recommendations()).toEqual([recommendation]);
  });

  it('loads history only once when switching to the history tab', async () => {
    const history$ = new Subject<TravelHistoryEntry[]>();
    recommendationService.getRecommendations.mockReturnValue(of([recommendation]));
    recommendationService.getHistory.mockReturnValue(history$);
    await createComponent();
    fixture.detectChanges();

    component.showTab('history');
    fixture.detectChanges();
    expect(component.activeTab()).toBe('history');
    expect(recommendationService.getHistory).toHaveBeenCalledTimes(1);
    expect(fixture.nativeElement.textContent).toContain('Loading your travel history');

    history$.next(historyEntries);
    fixture.detectChanges();

    const content = fixture.nativeElement.textContent as string;
    expect(content).toContain('Historic Trip');
    expect(content).toContain('Confirmed');
    expect(content).toContain('4/5');
    expect(content).toContain('Wonderful experience');
    expect(content).toContain('Cancelled Trip');
    expect(content).toContain('Cancelled');
    expect(content).toContain('Confirmed');

    component.showTab('recommended');
    component.showTab('history');
    expect(recommendationService.getHistory).toHaveBeenCalledTimes(1);
    expect(component.historyLoaded()).toBe(true);
  });

  it('shows a history error state and retries loading history', async () => {
    recommendationService.getRecommendations.mockReturnValue(of([]));
    recommendationService.getHistory
      .mockReturnValueOnce(throwError(() => new Error('boom')))
      .mockReturnValueOnce(of(historyEntries));
    await createComponent();
    fixture.detectChanges();

    component.showTab('history');
    fixture.detectChanges();
    expect(component.historyError()).toContain('could not load your travel history');
    expect(component.historyLoaded()).toBe(false);

    component.loadHistory();
    fixture.detectChanges();
    expect(component.historyError()).toBe('');
    expect(component.history()).toEqual(historyEntries);
    expect(component.historyLoading()).toBe(false);
  });

  it('shows the empty history state', async () => {
    recommendationService.getRecommendations.mockReturnValue(of([]));
    recommendationService.getHistory.mockReturnValue(of([]));
    await createComponent();
    fixture.detectChanges();

    component.showTab('history');
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Your travel history is empty');
  });

  it('refreshes the current tab', async () => {
    recommendationService.getRecommendations.mockReturnValue(of([recommendation]));
    recommendationService.getHistory.mockReturnValue(of(historyEntries));
    await createComponent();
    fixture.detectChanges();

    component.refreshCurrentTab();
    expect(recommendationService.getRecommendations).toHaveBeenCalledTimes(2);

    component.showTab('history');
    component.refreshCurrentTab();
    expect(recommendationService.getHistory).toHaveBeenCalledTimes(2);
  });

  it('formats destination and status labels with fallbacks', async () => {
    recommendationService.getRecommendations.mockReturnValue(of([]));
    await createComponent();
    fixture.detectChanges();

    expect(
      component.destinationLabel({
        ...recommendation,
        cities: [],
        countries: ['Morocco', 'Morocco', 'Spain'],
      }),
    ).toBe('Morocco · Spain');
    expect(component.destinationLabel({ ...recommendation, cities: [], countries: [] })).toBe(
      'Destination details available',
    );
    expect(component.destinationLabel({ ...recommendation, cities: null as unknown as string[], countries: null as unknown as string[] })).toBe(
      'Destination details available',
    );
    expect(component.statusLabel('PENDING_PAYMENT')).toBe('Pending Payment');
  });

  it('renders singular duration and recommendations without optional sections', async () => {
    recommendationService.getRecommendations.mockReturnValue(
      of([
        {
          ...recommendation,
          durationDays: 1,
          activities: [],
          transportTypes: [],
          reasons: [],
        },
      ]),
    );
    await createComponent();
    fixture.detectChanges();

    const content = fixture.nativeElement.textContent as string;
    expect(content).toContain('1 day');
    expect(content).not.toContain('1 days');
    expect(fixture.nativeElement.querySelector('.card-section')).toBeNull();
    expect(fixture.nativeElement.querySelector('.reasons-section')).toBeNull();
  });
});
