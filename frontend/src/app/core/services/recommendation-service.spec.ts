import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../../environments/environment';
import { RecommendationService } from './recommendation-service';

describe('RecommendationService', () => {
  let service: RecommendationService;
  let httpTestingController: HttpTestingController;
  const baseUrl = `${environment.apiUrl}/api/recommendations`;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(RecommendationService);
    httpTestingController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpTestingController.verify());

  it('fetches personalized recommendations with a default limit', () => {
    service.getRecommendations().subscribe((items) => expect(items).toEqual([]));

    const request = httpTestingController.expectOne(`${baseUrl}?limit=10`);
    expect(request.request.method).toBe('GET');
    request.flush([]);
  });

  it('fetches personalized recommendations with a custom limit', () => {
    service.getRecommendations(5).subscribe();

    const request = httpTestingController.expectOne(`${baseUrl}?limit=5`);
    expect(request.request.method).toBe('GET');
    request.flush([]);
  });

  it('fetches the travel history', () => {
    const history = [
      {
        travelId: 'travel-1',
        subscriptionId: 'sub-1',
        title: 'Trip',
        subscriptionStatus: 'CONFIRMED',
        confirmedAt: '2026-01-01',
        cancelledAt: null,
        startDate: '2026-02-01',
        endDate: '2026-02-05',
        rating: 5,
        comment: 'Great',
      },
    ];
    service.getHistory().subscribe((items) => expect(items).toEqual(history));

    const request = httpTestingController.expectOne(`${baseUrl}/history`);
    expect(request.request.method).toBe('GET');
    request.flush(history);
  });

  it('fetches the popular destinations', () => {
    const destinations = [{ name: 'Rabat', total: 3 }];
    service.getPopularDestinations().subscribe((items) => expect(items).toEqual(destinations));

    const request = httpTestingController.expectOne(`${baseUrl}/destinations/popular`);
    expect(request.request.method).toBe('GET');
    request.flush(destinations);
  });
});
