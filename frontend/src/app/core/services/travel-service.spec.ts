import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../../environments/environment';
import { TravelService } from './travel-service';
import { TravelStatus } from '../../shared/models/travel';
import { TransportType } from '../../shared/models/transportation';

describe('TravelService', () => {
  let service: TravelService;
  let httpTestingController: HttpTestingController;
  const baseUrl = `${environment.apiUrl}/api/travels`;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(TravelService);
    httpTestingController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpTestingController.verify());

  it('gets travel by ID under the Travel API route', () => {
    service.getTravelById('travel-id').subscribe();

    const httpRequest = httpTestingController.expectOne(`${baseUrl}/travel-id`);
    expect(httpRequest.request.method).toBe('GET');
    httpRequest.flush({});
  });

  it('requests autocomplete suggestions with the backend query contract', () => {
    service.suggestions('Rabat').subscribe();
    const request = httpTestingController.expectOne(`${baseUrl}/suggestions?q=Rabat`);
    expect(request.request.method).toBe('GET');
    request.flush([{ id: 'travel-1', title: 'Rabat, Morocco', type: 'DESTINATION' }]);
  });

  it('serializes search enums using backend enum names', () => {
    service
      .search({
        status: TravelStatus.PUBLISHED,
        transportType: TransportType.FLIGHT,
      })
      .subscribe();

    const httpRequest = httpTestingController.expectOne((request) => request.url === baseUrl);
    expect(httpRequest.request.params.get('status')).toBe('PUBLISHED');
    expect(httpRequest.request.params.get('transportType')).toBe('FLIGHT');
    httpRequest.flush({
      content: [],
      page: 0,
      size: 10,
      totalElements: 0,
      totalPages: 0,
    });
  });

  it('sends direct status and discount request bodies', () => {
    const statusRequest = { status: TravelStatus.PUBLISHED };
    service.changeStatus('travel-id', statusRequest).subscribe();

    const statusHttpRequest = httpTestingController.expectOne(`${baseUrl}/travel-id/status`);
    expect(statusHttpRequest.request.method).toBe('PATCH');
    expect(statusHttpRequest.request.body).toEqual({ status: 'PUBLISHED' });
    expect(statusHttpRequest.request.responseType).toBe('text');
    statusHttpRequest.flush('Travel status changed successfully');

    const discountRequest = { discountPercent: 15 };
    service.discountTravel('travel-id', discountRequest).subscribe();

    const discountHttpRequest = httpTestingController.expectOne(`${baseUrl}/travel-id/discount`);
    expect(discountHttpRequest.request.method).toBe('PATCH');
    expect(discountHttpRequest.request.body).toEqual(discountRequest);
    discountHttpRequest.flush({
      basePrice: 100,
      discountPercent: 15,
      finalPrice: 85,
    });
  });

  it('reads text responses from cancel and delete endpoints', () => {
    service.cancel('travel-id').subscribe();
    const cancelRequest = httpTestingController.expectOne(`${baseUrl}/travel-id/cancel`);
    expect(cancelRequest.request.responseType).toBe('text');
    cancelRequest.flush('Travel cancelled successfully');

    service.delete('travel-id').subscribe();
    const deleteRequest = httpTestingController.expectOne(`${baseUrl}/travel-id`);
    expect(deleteRequest.request.method).toBe('DELETE');
    expect(deleteRequest.request.responseType).toBe('text');
    deleteRequest.flush('Travel deleted successfully');
  });

  it('creates a travel without adding a trailing slash', () => {
    const request = {
      title: 'Weekend getaway',
      description: 'A short trip',
      startDate: '2026-07-01',
      endDate: '2026-07-03',
      basePrice: 400,
      discountPercent: 0,
    };
    service.create(request).subscribe();

    const httpRequest = httpTestingController.expectOne(baseUrl);
    expect(httpRequest.request.method).toBe('POST');
    expect(httpRequest.request.body).toEqual(request);
    httpRequest.flush({});
  });
});
