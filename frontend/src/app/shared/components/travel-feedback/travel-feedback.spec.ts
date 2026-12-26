import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, Subject, throwError } from 'rxjs';
import { FeedbackService } from '../../../core/services/feedback.service';
import { SubscriptionService } from '../../../core/services/subscription.service';
import { Feedback } from '../../models/feedback';
import { TravelSubscription } from '../../models/subscription';
import { TravelDetailResponse, TravelStatus } from '../../models/travel';
import { TravelFeedback } from './travel-feedback';

describe('TravelFeedback', () => {
  let fixture: ComponentFixture<TravelFeedback>;
  let component: TravelFeedback;
  const feedbackService = {
    getMyFeedback: vi.fn(),
    getTravelFeedback: vi.fn(),
    createFeedback: vi.fn(),
  };
  const subscriptionService = { listMine: vi.fn() };

  const travel: TravelDetailResponse = {
    id: 'travel-1',
    title: 'Atlas Escape',
    description: 'Mountain journey',
    startDate: '2025-07-01',
    endDate: '2025-07-05',
    durationInDays: 5,
    basePrice: 1000,
    discountPercent: 0,
    finalPrice: 1000,
    currency: 'MAD',
    status: TravelStatus.PUBLISHED,
    images: [],
    destinations: [],
    transportations: [],
    createdBy: 'manager-1',
    updatedBy: 'manager-1',
    createdAt: '2025-01-01T00:00:00Z',
    updatedAt: '2025-01-01T00:00:00Z',
  };

  const confirmedSubscription: TravelSubscription = {
    id: 'sub-1',
    travelId: 'travel-1',
    travelTitle: 'Atlas Escape',
    travelerId: 'traveler-1',
    status: 'CONFIRMED',
    amount: 1000,
    currency: 'MAD',
    expiresAt: null,
    createdAt: '2025-06-01T00:00:00Z',
    confirmedAt: '2025-06-01T00:00:00Z',
    cancelledAt: null,
  };

  const existingFeedback: Feedback = {
    id: 'fb-1',
    travelId: 'travel-1',
    subscriptionId: 'sub-1',
    travelerId: 'traveler-1',
    rating: 5,
    comment: 'Great trip!',
    createdAt: '2025-07-10T00:00:00Z',
    updatedAt: '2025-07-10T00:00:00Z',
  };

  beforeEach(async () => {
    feedbackService.getMyFeedback.mockReset().mockReturnValue(of([]));
    feedbackService.getTravelFeedback.mockReset().mockReturnValue(of([]));
    feedbackService.createFeedback.mockReset().mockReturnValue(of(existingFeedback));
    subscriptionService.listMine.mockReset().mockReturnValue(of([confirmedSubscription]));

    await TestBed.configureTestingModule({
      imports: [TravelFeedback],
      providers: [
        { provide: FeedbackService, useValue: feedbackService },
        { provide: SubscriptionService, useValue: subscriptionService },
      ],
    }).compileComponents();
  });

  async function createComponent(inputs: {
    travel?: TravelDetailResponse;
    userRole?: string;
    canEdit?: boolean;
    canViewFeedback?: boolean;
  } = {}): Promise<void> {
    fixture = TestBed.createComponent(TravelFeedback);
    fixture.componentRef.setInput('travel', inputs.travel ?? travel);
    fixture.componentRef.setInput('userRole', inputs.userRole ?? 'TRAVELER');
    fixture.componentRef.setInput('canEdit', inputs.canEdit ?? false);
    fixture.componentRef.setInput('canViewFeedback', inputs.canViewFeedback ?? false);
    component = fixture.componentInstance;
    fixture.detectChanges();
    await fixture.whenStable();
    await new Promise((resolve) => setTimeout(resolve, 0));
    fixture.detectChanges();
  }

  it('allows feedback only for an eligible traveler with a confirmed subscription', async () => {
    await createComponent();

    expect(component['mayReview']()).toBe(true);
    expect(component['canGiveFeedback']()).toBe(true);
  });

  it('blocks feedback when the subscription is not confirmed or the travel is ineligible', async () => {
    subscriptionService.listMine.mockReturnValue(of([{ ...confirmedSubscription, status: 'CANCELLED' }]));
    await createComponent();
    expect(component['canGiveFeedback']()).toBe(false);

    subscriptionService.listMine.mockReturnValue(of([confirmedSubscription]));
    await createComponent({ travel: { ...travel, endDate: '2099-07-05' } });
    expect(component['canGiveFeedback']()).toBe(false);

    await createComponent({ travel: { ...travel, status: TravelStatus.CANCELLED } });
    expect(component['canGiveFeedback']()).toBe(false);

    await createComponent({ userRole: 'TRAVEL_MANAGER' });
    expect(component['canGiveFeedback']()).toBe(false);
  });

  it('does not treat edit or review-view permissions as traveler feedback eligibility', async () => {
    await createComponent({ canEdit: true });
    expect(component['canGiveFeedback']()).toBe(false);

    await createComponent({ canViewFeedback: true, userRole: 'TRAVEL_MANAGER' });
    expect(component['canGiveFeedback']()).toBe(false);
  });

  it('hides the form once the traveler already submitted feedback', async () => {
    feedbackService.getMyFeedback.mockReturnValue(of([existingFeedback]));
    await createComponent();

    expect(component['myFeedback']()).toEqual(existingFeedback);
    expect(component['canGiveFeedback']()).toBe(false);
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Great trip!');
  });

  it('submits a trimmed review with the selected rating and confirmed subscription', async () => {
    await createComponent();

    component['selectRating'](5);
    component['onFeedbackInput']({ target: { value: '  Great trip!  ' } } as unknown as Event);
    component['submitFeedback']();

    expect(feedbackService.createFeedback).toHaveBeenCalledWith('travel-1', {
      subscriptionId: 'sub-1',
      rating: 5,
      comment: 'Great trip!',
    });
    expect(component['myFeedback']()).toEqual(existingFeedback);
    expect(component['feedbackMessage']()).toContain('Thank you for your feedback');
    expect(component['feedbackBusy']()).toBe(false);
  });

  it('validates rating, comment presence and comment length before submitting', async () => {
    await createComponent();

    component['submitFeedback']();
    expect(component['feedbackError']()).toBe('Please select a rating.');

    component['selectRating'](4);
    component['submitFeedback']();
    expect(component['feedbackError']()).toBe('Please add a comment.');

    component['onFeedbackInput']({ target: { value: 'x'.repeat(2001) } } as unknown as Event);
    component['submitFeedback']();
    expect(component['feedbackError']()).toContain('cannot exceed 2000 characters');
    expect(feedbackService.createFeedback).not.toHaveBeenCalled();
  });

  it('shows a duplicate error when the backend rejects a repeated review with 409', async () => {
    feedbackService.createFeedback.mockReturnValue(throwError(() => ({ status: 409 })));
    await createComponent();

    component['selectRating'](4);
    component['onFeedbackInput']({ target: { value: 'Again' } } as unknown as Event);
    component['submitFeedback']();

    expect(component['feedbackError']()).toBe('You have already submitted feedback for this travel.');
    expect(component['feedbackBusy']()).toBe(false);
  });

  it('shows loading and empty states for the reviews list', async () => {
    const pending = new Subject<Feedback[]>();
    feedbackService.getTravelFeedback.mockReturnValue(pending.asObservable());
    await createComponent({ canViewFeedback: true, userRole: 'TRAVEL_MANAGER' });

    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Loading reviews');

    pending.next([]);
    pending.complete();
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain('No reviews yet for this travel.');
  });

  it('loads reviews via canViewFeedback even when canEdit is false and retries after an error', async () => {
    feedbackService.getTravelFeedback
      .mockReturnValueOnce(throwError(() => new Error('unavailable')))
      .mockReturnValueOnce(of([existingFeedback]));
    await createComponent({ canEdit: false, canViewFeedback: true, userRole: 'TRAVEL_MANAGER' });

    expect(feedbackService.getTravelFeedback).toHaveBeenCalledWith('travel-1');
    expect(component['feedbackLoadError']()).toBe(true);
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('We couldn’t load reviews');

    (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('.fb-state button')
      ?.click();
    fixture.detectChanges();
    await new Promise((resolve) => setTimeout(resolve, 0));
    fixture.detectChanges();

    expect(component['feedbackLoadError']()).toBe(false);
    expect(component['travelFeedback']()).toEqual([existingFeedback]);
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Great trip!');
  });
});
