import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { Router, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { ManagerPayoutService } from '../../../core/services/manager-payout.service';
import { TravelService } from '../../../core/services/travel-service';
import { TravelStatus, TravelSummaryDto, TravelSuggestionDto } from '../../models/travel';
import { TransportType } from '../../models/transportation';
import { Travels } from './travels';

describe('Travels', () => {
  let component: Travels;
  let fixture: ComponentFixture<Travels>;
  const travelService = {
    search: vi.fn(),
    suggestions: vi.fn(),
    create: vi.fn(),
    delete: vi.fn(),
  };
  const payoutService = {
    updatePaypalEmail: vi.fn(),
  };
  const travel: TravelSummaryDto = {
    id: 'travel-1',
    title: 'Atlas Escape',
    startDate: '2026-07-01',
    endDate: '2026-07-05',
    basePrice: 1000,
    discountPercent: 20,
    status: TravelStatus.PUBLISHED,
    destinationCount: 2,
    mediaUrl: null,
  };

  beforeEach(async () => {
    travelService.search.mockReset().mockReturnValue(of({
      content: [travel],
      page: 0,
      size: 9,
      totalElements: 1,
      totalPages: 1,
    }));
    travelService.suggestions.mockReset().mockReturnValue(of([]));
    travelService.create.mockReset().mockReturnValue(of({}));
    travelService.delete.mockReset().mockReturnValue(of('deleted'));
    payoutService.updatePaypalEmail.mockReset().mockReturnValue(of({ paypalEmail: 'manager@example.com' }));

    await TestBed.configureTestingModule({
      imports: [Travels],
      providers: [
        provideRouter([]),
        { provide: TravelService, useValue: travelService },
        { provide: ManagerPayoutService, useValue: payoutService },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(Travels);
    component = fixture.componentInstance;
    fixture.detectChanges();
    await new Promise((resolve) => setTimeout(resolve, 10));
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('loads search results and exposes range and filter state', () => {
    expect(component['travels']()).toEqual([travel]);
    expect(component['rangeLabel']()).toBe('Showing 1–1 of 1');
    expect(component['finalPrice'](travel)).toBe(800);
    expect(component['durationDays'](travel)).toBe(5);
    expect(component['statusClass'](TravelStatus.PUBLISHED)).toBe('status-published');
  });

  it('updates filters and clears them', () => {
    component['setStatus'](TravelStatus.DRAFT);
    component['setTransport'](TransportType.TRAIN);
    component['setStartDate']('2026-07-01');
    component['setEndDate']('2026-07-10');
    component['setSize']('12');
    expect(component['hasFilters']()).toBe(true);

    component['clearFilters']();
    expect(component['q']()).toBe('');
    expect(component['status']()).toBeNull();
    expect(component['transport']()).toBeNull();
    expect(component['startDate']()).toBe('');
    expect(component['endDate']()).toBe('');
  });

  it('calculates page items and ignores invalid page navigation', () => {
    component['totalPages'].set(12);
    component['page'].set(5);
    expect(component['pageItems']()).toEqual([0, '…', 4, 5, 6, '…', 11]);

    component['goTo'](-1);
    component['goTo'](12);
    component['goTo'](5);
    expect(component['page']()).toBe(5);
    component['goTo'](6);
    expect(component['page']()).toBe(6);
  });

  it('opens details and create popups and resets create form', () => {
    const router = TestBed.inject(Router);
    const navigateSpy = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    component['openTravelDetails'](travel);
    expect(navigateSpy).toHaveBeenCalledWith(['/dashboard/travels', 'travel-1']);

    component['openCreatePopup']();
    expect(component['createOpen']()).toBe(true);
    expect(component['createForm'].value.title).toBe('');
  });

  it('rejects invalid and reversed create form dates', () => {
    component['openCreatePopup']();
    component['submitCreate']();
    expect(component['createError']()).toBe('Please complete all required fields with valid values.');

    component['createForm'].setValue({
      title: 'Atlas',
      description: 'Mountain trip',
      startDate: '2026-08-10',
      endDate: '2026-08-09',
      basePrice: 500,
      discountPercent: 10,
    });
    component['submitCreate']();
    expect(component['createError']()).toBe('End date must be on or after the start date.');
  });

  it('creates and deletes travels, handling errors', () => {
    component['createForm'].setValue({
      title: 'Atlas',
      description: 'Mountain trip',
      startDate: '2026-07-01',
      endDate: '2026-07-05',
      basePrice: 500,
      discountPercent: 10,
    });
    component['submitCreate']();
    expect(travelService.create).toHaveBeenCalled();
    expect(component['createOpen']()).toBe(false);

    travelService.delete.mockReturnValue(throwError(() => new Error('failed')));
    component['requestDelete'](travel);
    component['confirmDelete']();
    expect(component['deleting']()).toBe(false);

    travelService.delete.mockReturnValue(of('deleted'));
    component['requestDelete'](travel);
    component['confirmDelete']();
    expect(component['travelPendingDelete']()).toBeNull();
  });

  it('prompts for a payout email and resumes creation after saving it', () => {
    travelService.create.mockReturnValueOnce(throwError(() => new HttpErrorResponse({ status: 428 })));
    component['openCreatePopup']();
    component['createForm'].setValue({
      title: 'First trip',
      description: 'Mountain trip',
      startDate: '2026-07-01',
      endDate: '2026-07-05',
      basePrice: 500,
      discountPercent: 10,
    });

    component['submitCreate']();

    expect(component['createOpen']()).toBe(false);
    expect(component['payoutEmailOpen']()).toBe(true);
    component['payoutEmailForm'].controls.paypalEmail.setValue('manager@example.com');
    component['savePayoutEmail']();

    expect(payoutService.updatePaypalEmail).toHaveBeenCalledWith('manager@example.com');
    expect(travelService.create).toHaveBeenCalledTimes(2);
    expect(component['payoutEmailOpen']()).toBe(false);
  });

  it('handles search errors and exposes helper fallbacks', async () => {
    travelService.search.mockReturnValue(throwError(() => new Error('failed')));
    component['refresh']();
    await new Promise((resolve) => setTimeout(resolve, 10));
    expect(component['error']()).toBe(true);
    expect(component['cover'](travel)).toContain('linear-gradient');
    expect(component['statusLabel'](TravelStatus.CANCELLED)).toBe('Cancelled');
    expect(component['statusIcon'](null as unknown as TravelStatus)).toBe('compass');
  });

  it('guards delete and create popup while busy', () => {
    component['saving'].set(true);
    component['closeCreatePopup']();
    expect(component['createOpen']()).toBe(false);

    component['saving'].set(false);
    component['deleting'].set(true);
    component['requestDelete'](travel);
    expect(component['travelPendingDelete']()).toBeNull();
  });

  it('shows suggestions while typing but searches travels only after submit', async () => {
    vi.useFakeTimers();
    travelService.search.mockClear();
    travelService.suggestions.mockClear();
    component['searchControl'].setValue('Rabat');
    expect(component['q']()).toBe('');
    expect(travelService.suggestions).not.toHaveBeenCalled();

    await vi.advanceTimersByTimeAsync(250);
    expect(travelService.suggestions).toHaveBeenCalledWith('Rabat');
    expect(component['q']()).toBe('');
    expect(travelService.search).not.toHaveBeenCalled();

    component['submitSearch']();
    expect(component['q']()).toBe('Rabat');
    vi.useRealTimers();
  });

  it('validates and applies price filters with clear errors', () => {
    component['setPrice']('max', '100.50');
    expect(component['maxPrice']()).toBe(100.5);
    expect(component['priceError']()).toBe('');

    component['setPrice']('min', '50');
    expect(component['minPrice']()).toBe(50);
    expect(component['priceError']()).toBe('');

    component['setPrice']('min', '-1');
    expect(component['minPrice']()).toBe(50);
    expect(component['priceError']()).toBe('Enter a non-negative price with up to 2 decimal places.');

    component['setPrice']('min', '10.123');
    expect(component['minPrice']()).toBe(50);
    expect(component['priceError']()).toBe('Enter a non-negative price with up to 2 decimal places.');

    component['setPrice']('min', 'abc');
    expect(component['minPrice']()).toBe(50);
    expect(component['priceError']()).toBe('Enter a non-negative price with up to 2 decimal places.');

    component['setPrice']('min', '200');
    expect(component['minPrice']()).toBe(50);
    expect(component['priceError']()).toBe('Minimum price must be less than or equal to maximum price.');

    component['setPrice']('max', '10');
    expect(component['maxPrice']()).toBe(100.5);
    expect(component['priceError']()).toBe('Minimum price must be less than or equal to maximum price.');

    component['setPrice']('max', '500');
    expect(component['maxPrice']()).toBe(500);
    expect(component['priceError']()).toBe('');

    component['setPrice']('min', '');
    expect(component['minPrice']()).toBeNull();
    component['setPrice']('max', '');
    expect(component['maxPrice']()).toBeNull();

    component['setPrice']('min', '-5');
    component['clearFilters']();
    expect(component['priceError']()).toBe('');
    expect(component['minPrice']()).toBeNull();
    expect(component['maxPrice']()).toBeNull();
  });

  it('tracks every filter independently and validates sort values', () => {
    component['clearFilters']();
    expect(component['hasFilters']()).toBe(false);

    component['q'].set('beach');
    expect(component['hasFilters']()).toBe(true);
    component['q'].set('');

    component['status'].set(TravelStatus.DRAFT);
    expect(component['hasFilters']()).toBe(true);
    component['status'].set(null);

    component['transport'].set(TransportType.BUS);
    expect(component['hasFilters']()).toBe(true);
    component['transport'].set(null);

    component['startDate'].set('2026-07-01');
    expect(component['hasFilters']()).toBe(true);
    component['startDate'].set('');

    component['endDate'].set('2026-07-10');
    expect(component['hasFilters']()).toBe(true);
    component['endDate'].set('');

    component['minPrice'].set(10);
    expect(component['hasFilters']()).toBe(true);
    component['minPrice'].set(null);

    component['maxPrice'].set(100);
    expect(component['hasFilters']()).toBe(true);
    component['maxPrice'].set(null);

    component['setSort']('price-asc');
    expect(component['sort']()).toBe('price-asc');
    expect(component['hasFilters']()).toBe(true);
    component['setSort']('price-desc');
    expect(component['sort']()).toBe('price-desc');
    component['setSort']('date');
    expect(component['sort']()).toBe('date');
    component['setSort']('invalid');
    expect(component['sort']()).toBe('date');
  });

  it('handles suggestion keyboard navigation and selection', () => {
    const router = TestBed.inject(Router);
    const navigateSpy = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    const suggestions: TravelSuggestionDto[] = [
      { id: 'destination-1', title: 'Rabat, Morocco', type: 'DESTINATION' },
      { id: 'travel-2', title: 'Rabat tour', type: 'TRAVEL' },
    ];
    component['suggestions'].set(suggestions);
    component['suggestionsOpen'].set(true);

    component['handleSearchKeydown'](new KeyboardEvent('keydown', { key: 'ArrowDown' }));
    expect(component['activeSuggestion']()).toBe(0);
    component['handleSearchKeydown'](new KeyboardEvent('keydown', { key: 'ArrowDown' }));
    expect(component['activeSuggestion']()).toBe(1);
    component['handleSearchKeydown'](new KeyboardEvent('keydown', { key: 'ArrowDown' }));
    expect(component['activeSuggestion']()).toBe(0);
    component['handleSearchKeydown'](new KeyboardEvent('keydown', { key: 'ArrowUp' }));
    expect(component['activeSuggestion']()).toBe(1);
    component['handleSearchKeydown'](new KeyboardEvent('keydown', { key: 'ArrowUp' }));
    expect(component['activeSuggestion']()).toBe(0);

    component['handleSearchKeydown'](new KeyboardEvent('keydown', { key: 'Enter' }));
    expect(component['q']()).toBe('Rabat, Morocco');
    expect(navigateSpy).not.toHaveBeenCalled();

    component['searchControl'].setValue('ignored');
    component['suggestionsOpen'].set(true);
    component['activeSuggestion'].set(0);
    component['handleSearchKeydown'](new KeyboardEvent('keydown', { key: 'ArrowDown' }));
    component['handleSearchKeydown'](new KeyboardEvent('keydown', { key: 'Enter' }));
    expect(navigateSpy).toHaveBeenCalledWith(['/dashboard/travels', 'travel-2']);

    component['suggestionsOpen'].set(true);
    component['handleSearchKeydown'](new KeyboardEvent('keydown', { key: 'Escape' }));
    expect(component['suggestionsOpen']()).toBe(false);
    expect(component['activeSuggestion']()).toBe(-1);

    component['suggestionsOpen'].set(false);
    const inactiveEvent = new KeyboardEvent('keydown', { key: 'ArrowDown', cancelable: true });
    component['handleSearchKeydown'](inactiveEvent);
    expect(inactiveEvent.defaultPrevented).toBe(false);

    component['searchControl'].setValue('  Atlas  ');
    component['handleSearchKeydown'](new KeyboardEvent('keydown', { key: 'Enter' }));
    expect(component['q']()).toBe('Atlas');
  });

  it('handles suggestion loading and error branches', async () => {
    vi.useFakeTimers();
    travelService.suggestions.mockClear();

    component['searchControl'].setValue('R');
    await vi.advanceTimersByTimeAsync(250);
    expect(travelService.suggestions).not.toHaveBeenCalled();
    expect(component['suggestionsLoading']()).toBe(false);

    travelService.suggestions.mockReturnValue(throwError(() => new Error('failed')));
    component['searchControl'].setValue('Rabat');
    await vi.advanceTimersByTimeAsync(250);
    expect(component['suggestionsError']()).toBe(true);
    expect(component['suggestionsLoading']()).toBe(false);

    travelService.suggestions.mockReturnValue(of(
      Array.from({ length: 12 }, (_, index) => ({
        id: `travel-${index}`,
        title: `Trip ${index}`,
        type: 'TRAVEL' as const,
      })),
    ));
    component['searchControl'].setValue('Trips');
    await vi.advanceTimersByTimeAsync(250);
    expect(component['suggestions']()).toHaveLength(10);
    expect(component['suggestionsError']()).toBe(false);
    vi.useRealTimers();
  });

  it('handles create and delete failure paths and page rollback', () => {
    component['submitCreate']();
    component['createForm'].setValue({
      title: 'Atlas',
      description: 'Mountain trip',
      startDate: '2026-07-01',
      endDate: '2026-07-05',
      basePrice: 500,
      discountPercent: 10,
    });
    travelService.create.mockReturnValue(throwError(() => new Error('failed')));
    component['submitCreate']();
    expect(component['saving']()).toBe(false);
    expect(component['createError']()).toContain('couldn’t create');

    component['confirmDelete']();
    component['requestDelete'](travel);
    component['cancelDelete']();
    expect(component['travelPendingDelete']()).toBeNull();

    component['page'].set(1);
    component['requestDelete'](travel);
    component['confirmDelete']();
    expect(component['page']()).toBe(0);
    expect(component['travelPendingDelete']()).toBeNull();

    component['deleting'].set(true);
    component['cancelDelete']();
    expect(component['deleting']()).toBe(true);
  });

  it('uses fallbacks for missing discounts and unknown statuses', () => {
    expect(component['finalPrice']({ ...travel, discountPercent: 0 })).toBe(1000);
    expect(component['statusLabel']('UNKNOWN' as TravelStatus)).toBe('UNKNOWN');
    expect(component['statusIcon'](TravelStatus.PUBLISHED)).toBe('rocket');
  });
});
