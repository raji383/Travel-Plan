import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../../environments/environment';
import { CreateAccommodationRequest } from '../../shared/models/accommodation';
import { AccommodationService } from './accommodation-service';

describe('AccommodationService', () => {
  let service: AccommodationService;
  let httpTestingController: HttpTestingController;
  const baseUrl = `${environment.apiUrl}/api/travels`;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(AccommodationService);
    httpTestingController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpTestingController.verify());

  it('creates accommodation under a destination', () => {
    const request: CreateAccommodationRequest = {
      name: 'Harbor Hotel',
      price: 120,
    };
    service.create(request, 'destination-id').subscribe();

    const httpRequest = httpTestingController.expectOne(`${baseUrl}/destination-id/accommodations`);
    expect(httpRequest.request.method).toBe('POST');
    expect(httpRequest.request.body).toEqual(request);
    httpRequest.flush({
      id: 'accommodation-id',
      ...request,
      address: null,
      checkIn: null,
      checkOut: null,
    });
  });

  it('deletes accommodation with DELETE', () => {
    service.delete('accommodation-id').subscribe();

    const httpRequest = httpTestingController.expectOne(
      `${baseUrl}/accommodation-id/accommodations`,
    );
    expect(httpRequest.request.method).toBe('DELETE');
    httpRequest.flush(null, { status: 204, statusText: 'No Content' });
  });
});
