import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { FeedbackService } from '../../../core/services/feedback.service';
import { Feedback } from '../../models/feedback';
import { AdminFeedback } from './admin-feedback';

describe('AdminFeedback', () => {
  let fixture: ComponentFixture<AdminFeedback>;
  let component: AdminFeedback;
  const feedbackService = {
    getAdminFeedback: vi.fn(),
    deleteFeedback: vi.fn(),
  };

  const feedback: Feedback[] = [
    {
      id: 'fb-1',
      travelId: 'travel-1',
      subscriptionId: 'sub-1',
      travelerId: 'traveler-1',
      rating: 5,
      comment: 'Great trip!',
      createdAt: '2025-07-10T00:00:00Z',
      updatedAt: '2025-07-10T00:00:00Z',
    },
    {
      id: 'fb-2',
      travelId: 'travel-2',
      subscriptionId: 'sub-2',
      travelerId: 'traveler-2',
      rating: 3,
      comment: 'It was okay.',
      createdAt: '2025-07-12T00:00:00Z',
      updatedAt: '2025-07-12T00:00:00Z',
    },
  ];

  beforeEach(async () => {
    feedbackService.getAdminFeedback.mockReset().mockReturnValue(of(feedback));
    feedbackService.deleteFeedback.mockReset().mockReturnValue(of(undefined));

    await TestBed.configureTestingModule({
      imports: [AdminFeedback],
      providers: [{ provide: FeedbackService, useValue: feedbackService }],
    }).compileComponents();

    fixture = TestBed.createComponent(AdminFeedback);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('loads the global review listing with summary metrics', () => {
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(feedbackService.getAdminFeedback).toHaveBeenCalledOnce();
    expect(text).toContain('Great trip!');
    expect(text).toContain('It was okay.');
    expect(text).toContain('Total reviews');
    expect(text).toContain('4.0');
    expect(component['averageRating']()).toBe(4);
  });

  it('shows loading and empty states', () => {
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Great trip!');

    feedbackService.getAdminFeedback.mockReturnValue(of([]));
    const emptyFixture = TestBed.createComponent(AdminFeedback);
    emptyFixture.detectChanges();
    expect((emptyFixture.nativeElement as HTMLElement).textContent).toContain('No feedback yet');
  });

  it('shows an error state and retries loading feedback', () => {
    feedbackService.getAdminFeedback.mockReset()
      .mockReturnValueOnce(throwError(() => new Error('unavailable')))
      .mockReturnValueOnce(of(feedback));

    const errorFixture = TestBed.createComponent(AdminFeedback);
    errorFixture.detectChanges();
    expect((errorFixture.nativeElement as HTMLElement).textContent).toContain('We could not load feedback');

    (errorFixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('.state.error button')
      ?.click();
    errorFixture.detectChanges();

    expect(feedbackService.getAdminFeedback).toHaveBeenCalledTimes(2);
    expect((errorFixture.nativeElement as HTMLElement).textContent).toContain('Great trip!');
  });

  it('confirms and deletes a review from the listing', () => {
    (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('.danger-link')
      ?.click();
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Delete this review?');

    (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('.btn-danger')
      ?.click();
    fixture.detectChanges();

    expect(feedbackService.deleteFeedback).toHaveBeenCalledWith('fb-1');
    expect(component['feedback']()).toHaveLength(1);
    expect(component['actionMessage']()).toBe('Feedback deleted.');
  });

  it('cancels deletion without calling the API and surfaces delete failures', () => {
    (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('.danger-link')
      ?.click();
    fixture.detectChanges();
    (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('.confirm .btn-secondary')
      ?.click();
    fixture.detectChanges();
    expect(feedbackService.deleteFeedback).not.toHaveBeenCalled();

    feedbackService.deleteFeedback.mockReturnValue(throwError(() => new Error('denied')));
    (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('.danger-link')
      ?.click();
    fixture.detectChanges();
    (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('.btn-danger')
      ?.click();
    fixture.detectChanges();

    expect(component['actionError']()).toContain('We could not delete this feedback');
    expect(component['feedback']()).toHaveLength(2);
  });
});
