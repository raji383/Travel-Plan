import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { environment } from '../../../../environments/environment';
import { PopularDestinations } from './popular-destinations';

describe('PopularDestinations', () => {
  let fixture: ComponentFixture<PopularDestinations>;
  let httpTestingController: HttpTestingController;
  const endpoint = `${environment.apiUrl}/api/recommendations/destinations/popular`;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [PopularDestinations],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(PopularDestinations);
    httpTestingController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpTestingController.verify());

  it('loads and displays ranked destinations from the Recommendation API', () => {
    fixture.detectChanges();

    const request = httpTestingController.expectOne(endpoint);
    expect(request.request.method).toBe('GET');
    request.flush([
      { name: 'Rabat', total: 5 },
      { name: 'Marrakech', total: 3 },
    ]);
    fixture.detectChanges();

    const content = fixture.nativeElement.textContent as string;
    expect(content).toContain('Rabat');
    expect(content).toContain('Marrakech');
    expect(content).toContain('Top 2 destinations');
    expect(fixture.nativeElement.querySelectorAll('.destination-card').length).toBe(2);
  });

  it('shows a retry state when the destinations request fails', () => {
    fixture.detectChanges();
    httpTestingController.expectOne(endpoint).flush({}, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain(
      'Unable to load popular destinations. Please try again.',
    );
    expect(fixture.nativeElement.querySelector('[role="alert"]')).not.toBeNull();
  });
});
