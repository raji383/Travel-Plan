import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../../environments/environment';
import { CreateTransportationRequest, TransportType } from '../../shared/models/transportation';
import { TransportationService } from './transportation-service';

describe('TransportationService', () => {
  let service: TransportationService;
  let httpTestingController: HttpTestingController;
  const baseUrl = `${environment.apiUrl}/api/travels`;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(TransportationService);
    httpTestingController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpTestingController.verify());

  it('sends transport enum names when creating transportation', () => {
    const request: CreateTransportationRequest = {
      type: TransportType.FLIGHT,
      origin: 'Paris',
      destination: 'Rome',
      price: 180,
    };
    service.create(request, 'travel-id').subscribe();

    const httpRequest = httpTestingController.expectOne(`${baseUrl}/travel-id/transportations`);
    expect(httpRequest.request.method).toBe('POST');
    expect(httpRequest.request.body).toEqual({
      ...request,
      type: 'FLIGHT',
    });
    httpRequest.flush({
      id: 'transportation-id',
      ...request,
      departureTime: null,
      arrivalTime: null,
    });
  });

  it('deletes transportation with DELETE', () => {
    service.delete('transportation-id').subscribe();

    const httpRequest = httpTestingController.expectOne(
      `${baseUrl}/transportation-id/transportations`,
    );
    expect(httpRequest.request.method).toBe('DELETE');
    httpRequest.flush(null, { status: 204, statusText: 'No Content' });
  });
});
