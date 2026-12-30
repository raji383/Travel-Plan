import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { FeedbackService } from '../../core/services/feedback.service';
import { ReportService } from '../../core/services/report.service';
import { TravelService } from '../../core/services/travel-service';
import { Feedback } from '../../shared/models/feedback';
import { TravelDetailResponse } from '../../shared/models/travel';
import { ManagerDashboard } from './manager-dashboard';

describe('ManagerDashboard', () => {
  let fixture: ComponentFixture<ManagerDashboard>;
  let component: ManagerDashboard;
  const feedbackService = { getManagerFeedback: vi.fn() };
  const travelService = { getTravelById: vi.fn() };
  const reportService = { getManagerReportCount: vi.fn() };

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
      travelId: 'travel-1',
      subscriptionId: 'sub-2',
      travelerId: 'traveler-2',
      rating: 3,
      comment: 'Good but busy.',
      createdAt: '2025-07-12T00:00:00Z',
      updatedAt: '2025-07-12T00:00:00Z',
    },
    {
      id: 'fb-3',
      travelId: 'travel-2',
      subscriptionId: 'sub-3',
      travelerId: 'traveler-3',
      rating: 4,
      comment: 'Lovely city.',
      createdAt: '2025-07-14T00:00:00Z',
      updatedAt: '2025-07-14T00:00:00Z',
    },
  ];

  beforeEach(async () => {
    feedbackService.getManagerFeedback.mockReset().mockReturnValue(of(feedback));
    reportService.getManagerReportCount.mockReset().mockReturnValue(of({ reportCount: 2 }));
    travelService.getTravelById.mockReset().mockImplementation((id: string) =>
      of({
        id,
        title: id === 'travel-1' ? 'Atlas Escape' : 'City Weekend',
      } as TravelDetailResponse),
    );

    await TestBed.configureTestingModule({
      imports: [ManagerDashboard],
      providers: [
        provideRouter([]),
        { provide: FeedbackService, useValue: feedbackService },
        { provide: TravelService, useValue: travelService },
        { provide: ReportService, useValue: reportService },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(ManagerDashboard);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('shows an overview and groups reviews per travel with titles', () => {
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(feedbackService.getManagerFeedback).toHaveBeenCalledOnce();
    expect(component['averageRating']()).toBe(4);
    expect(component['groups']()).toHaveLength(2);
    expect(component['groups']()[0].travelId).toBe('travel-2');
    expect(text).toContain('Total reviews');
    expect(text).toContain('Travels reviewed');
    expect(text).toContain('Atlas Escape');
    expect(text).toContain('City Weekend');
    expect(text).toContain('Great trip!');
    expect(text).toContain('Lovely city.');
  });

  it('shows an empty state when the manager has no feedback', () => {
    feedbackService.getManagerFeedback.mockReturnValue(of([]));
    const emptyFixture = TestBed.createComponent(ManagerDashboard);
    emptyFixture.detectChanges();

    expect((emptyFixture.nativeElement as HTMLElement).textContent).toContain('No feedback yet');
  });

  it('shows an error state and retries loading manager feedback', () => {
    feedbackService.getManagerFeedback.mockReset()
      .mockReturnValueOnce(throwError(() => new Error('unavailable')))
      .mockReturnValueOnce(of(feedback));

    const errorFixture = TestBed.createComponent(ManagerDashboard);
    errorFixture.detectChanges();
    expect((errorFixture.nativeElement as HTMLElement).textContent).toContain('We could not load your feedback');

    (errorFixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('.state.error button')
      ?.click();
    errorFixture.detectChanges();

    expect(feedbackService.getManagerFeedback).toHaveBeenCalledTimes(2);
    expect((errorFixture.nativeElement as HTMLElement).textContent).toContain('Atlas Escape');
  });

  it('falls back to a short travel id when travel details cannot be loaded', () => {
    travelService.getTravelById.mockReturnValue(throwError(() => new Error('missing')));
    const fallbackFixture = TestBed.createComponent(ManagerDashboard);
    fallbackFixture.detectChanges();

    expect((fallbackFixture.nativeElement as HTMLElement).textContent).toContain('Travel travel-1');
  });
});
