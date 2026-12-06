import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../../environments/environment';
import { CreateActivityRequest } from '../../shared/models/activity';
import { ActivityService } from './activity-service';

describe('ActivityService', () => {
  let service: ActivityService;
  let httpTestingController: HttpTestingController;
  const baseUrl = `${environment.apiUrl}/api/travels`;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(ActivityService);
    httpTestingController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpTestingController.verify());

  it('creates activity under a destination', () => {
    const request: CreateActivityRequest = {
      name: 'City Tour',
      price: 35,
      optional: false,
    };
    service.create(request, 'destination-id').subscribe();

    const httpRequest = httpTestingController.expectOne(`${baseUrl}/destination-id/activities`);
    expect(httpRequest.request.method).toBe('POST');
    expect(httpRequest.request.body).toEqual(request);
    httpRequest.flush({
      id: 'activity-id',
      ...request,
      description: null,
      activityDate: null,
    });
  });

  it('deletes activity with DELETE', () => {
    service.delete('activity-id').subscribe();

    const httpRequest = httpTestingController.expectOne(`${baseUrl}/activity-id/activities`);
    expect(httpRequest.request.method).toBe('DELETE');
    httpRequest.flush(null, { status: 204, statusText: 'No Content' });
  });
});
