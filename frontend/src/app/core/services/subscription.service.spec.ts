import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { environment } from '../../../environments/environment';
import { SubscriptionService } from './subscription.service';

describe('SubscriptionService', () => {
  let service: SubscriptionService;
  let http: HttpTestingController;
  const apiUrl = `${environment.apiUrl}/api`;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(SubscriptionService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('lists the signed-in traveler submissions', () => {
    service.listMine().subscribe();
    const request = http.expectOne(`${apiUrl}/subscriptions/me`);
    expect(request.request.method).toBe('GET');
    request.flush([]);
  });

  it('loads completed trip and cancellation totals for the profile', () => {
    service.statsMine().subscribe();
    const request = http.expectOne(`${apiUrl}/subscriptions/me/stats`);
    expect(request.request.method).toBe('GET');
    request.flush({ pastTrips: 2, cancellations: 1 });
  });

  it('creates a subscription and checks availability through the travel API', () => {
    service.subscribeToTravel('travel 1').subscribe();
    const create = http.expectOne(`${apiUrl}/travels/travel%201/subscriptions`);
    expect(create.request.method).toBe('POST');
    expect(create.request.body).toEqual({});
    create.flush({});

    service.availability('travel 1').subscribe();
    const availability = http.expectOne(`${apiUrl}/travels/travel%201/availability`);
    expect(availability.request.method).toBe('GET');
    availability.flush({ travelId: 'travel 1', capacity: 4, taken: 2, available: 2 });
  });

  it('cancels a subscription using the current-submission endpoint', () => {
    service.cancel('submission-1').subscribe();
    const request = http.expectOne(`${apiUrl}/subscriptions/submission-1/cancel`);
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({});
    request.flush({});
  });

  it('loads a traveler profile scoped to the selected owned travel', () => {
    service.getManagerTravelerProfile('travel-1', 'traveler-9').subscribe();
    const request = http.expectOne(`${apiUrl}/travels/travel-1/subscribers/traveler-9/profile`);
    expect(request.request.method).toBe('GET');
    request.flush({ username: 'Taylor', lastName: 'Reed', participationHistory: [] });
  });
});
