import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { environment } from '../../../environments/environment';
import { AuthService } from './auth.service';

describe('AuthService', () => {
  let service: AuthService;
  let httpTestingController: HttpTestingController;

  beforeEach(() => {
    localStorage.removeItem('jwtToken');
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(AuthService);
    httpTestingController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpTestingController.verify();
    localStorage.removeItem('jwtToken');
  });

  it('sends login credentials and stores the token returned by the API', () => {
    const credentials = { username: 'traveler@example.com', password: 'password123' };
    service.login(credentials).subscribe();

    const request = httpTestingController.expectOne(`${environment.apiUrl}/api/auth/login`);
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(credentials);
    request.flush({ token: 'signed-in-token' });

    expect(localStorage.getItem('jwtToken')).toBe('signed-in-token');
  });

  it('sends registration details to the registration endpoint without signing in', () => {
    const registration = {
      username: 'Taylor',
      lastName: 'Traveler',
      email: 'taylor@example.com',
      phone: '555-0100',
      password: 'password123',
      confirmPassword: 'password123',
    };

    service.register(registration).subscribe();

    const request = httpTestingController.expectOne(`${environment.apiUrl}/api/auth/register`);
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(registration);
    request.flush({
      id: 'user-id',
      username: 'Taylor',
      email: 'taylor@example.com',
      role: 'TRAVELER',
      lastName: 'Traveler',
      phone: '555-0100',
      enabled: true,
    });

    expect(localStorage.getItem('jwtToken')).toBeNull();
  });
});
