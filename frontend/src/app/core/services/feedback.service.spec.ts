import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { environment } from '../../../environments/environment';
import { FeedbackService } from './feedback.service';
import { CreateFeedbackRequest, Feedback } from '../../shared/models/feedback';

describe('FeedbackService', () => {
  let service: FeedbackService;
  let http: HttpTestingController;
  const apiUrl = `${environment.apiUrl}/api/feedback`;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(FeedbackService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('gets the signed-in user feedback', () => {
    const expected: Feedback[] = [
      {
        id: 'fb-1',
        travelId: 'travel-1',
        subscriptionId: 'sub-1',
        travelerId: 'traveler-1',
        rating: 5,
        comment: 'Great trip!',
        createdAt: '2026-01-01T00:00:00Z',
        updatedAt: '2026-01-01T00:00:00Z',
      },
    ];

    service.getMyFeedback().subscribe();
    const request = http.expectOne(`${apiUrl}/me`);
    expect(request.request.method).toBe('GET');
    request.flush(expected);
  });

  it('gets feedback for a specific travel', () => {
    const expected: Feedback[] = [
      {
        id: 'fb-1',
        travelId: 'travel-1',
        subscriptionId: 'sub-1',
        travelerId: 'traveler-1',
        rating: 4,
        comment: 'Nice experience',
        createdAt: '2026-01-01T00:00:00Z',
        updatedAt: '2026-01-01T00:00:00Z',
      },
    ];

    service.getTravelFeedback('travel-1').subscribe();
    const request = http.expectOne(`${apiUrl}/travels/travel-1`);
    expect(request.request.method).toBe('GET');
    request.flush(expected);
  });

  it('gets manager feedback for owned travels', () => {
    service.getManagerFeedback().subscribe();
    const request = http.expectOne(`${apiUrl}/manager`);
    expect(request.request.method).toBe('GET');
    request.flush([]);
  });

  it('gets a traveler feedback only through the manager-scoped endpoint', () => {
    service.getManagerTravelerFeedback('traveler 9').subscribe();
    const request = http.expectOne(`${apiUrl}/manager/travelers/traveler%209`);
    expect(request.request.method).toBe('GET');
    request.flush([]);
  });

  it('gets all feedback for admins', () => {
    service.getAdminFeedback().subscribe();
    const request = http.expectOne(`${apiUrl}/admin`);
    expect(request.request.method).toBe('GET');
    request.flush([]);
  });

  it('deletes feedback as a moderator', () => {
    service.deleteFeedback('fb-1').subscribe();
    const request = http.expectOne(`${apiUrl}/fb-1`);
    expect(request.request.method).toBe('DELETE');
    request.flush(null);
  });

  it('creates feedback with the correct payload', () => {
    const created: Feedback = {
      id: 'fb-1',
      travelId: 'travel-1',
      subscriptionId: 'sub-1',
      travelerId: 'traveler-1',
      rating: 5,
      comment: 'Excellent!',
      createdAt: '2026-01-01T00:00:00Z',
      updatedAt: '2026-01-01T00:00:00Z',
    };
    const request: CreateFeedbackRequest = {
      subscriptionId: 'sub-1',
      rating: 5,
      comment: 'Excellent!',
    };

    service.createFeedback('travel-1', request).subscribe();
    const create = http.expectOne(`${apiUrl}/travels/travel-1`);
    expect(create.request.method).toBe('POST');
    expect(create.request.body).toEqual(request);
    create.flush(created);
  });
});
