import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../../environments/environment';
import { DestinationService } from './destination-service';

describe('DestinationService', () => {
  let service: DestinationService;
  let httpTestingController: HttpTestingController;
  const baseUrl = `${environment.apiUrl}/api/travels`;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(DestinationService);
    httpTestingController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpTestingController.verify());

  it('deletes destination with DELETE', () => {
    service.delete('destination-id').subscribe();

    const httpRequest = httpTestingController.expectOne(`${baseUrl}/destination-id/destinations`);
    expect(httpRequest.request.method).toBe('DELETE');
    httpRequest.flush(null, { status: 204, statusText: 'No Content' });
  });
});
