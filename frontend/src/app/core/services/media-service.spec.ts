import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../../environments/environment';
import { MediaService } from './media-service';

describe('MediaService', () => {
  let service: MediaService;
  let httpTestingController: HttpTestingController;
  const baseUrl = `${environment.apiUrl}/api/travels/media`;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(MediaService);
    httpTestingController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpTestingController.verify());

  it('gets media from the Travel API routes', () => {
    service.getMediaById('media-id').subscribe();
    const byIdRequest = httpTestingController.expectOne(`${baseUrl}/media-id`);
    expect(byIdRequest.request.method).toBe('GET');
    byIdRequest.flush({ id: 'media-id', url: '/photo.jpg', publicId: 'photo' });

    service.getTravelMedia('travel-id').subscribe();
    const byTravelRequest = httpTestingController.expectOne(`${baseUrl}/travel-id/images`);
    expect(byTravelRequest.request.method).toBe('GET');
    byTravelRequest.flush([]);
  });

  it('sends media public IDs as query parameters for deletion', () => {
    const publicId = 'travel/photos/cover';
    service.delete(publicId).subscribe();

    const httpRequest = httpTestingController.expectOne(
      (request) => request.url === baseUrl && request.params.get('publicId') === publicId,
    );
    expect(httpRequest.request.method).toBe('DELETE');
    httpRequest.flush({ id: 'media-id', url: '/photo.jpg', publicId });
  });
});
