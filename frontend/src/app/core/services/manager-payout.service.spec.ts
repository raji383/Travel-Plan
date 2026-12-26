import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { environment } from '../../../environments/environment';
import { ManagerPayoutService } from './manager-payout.service';

describe('ManagerPayoutService', () => {
  let service: ManagerPayoutService;
  let httpTestingController: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(ManagerPayoutService);
    httpTestingController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpTestingController.verify());

  it('gets the current PayPal payout email', () => {
    service.getPaypalEmail().subscribe((response) => {
      expect(response.paypalEmail).toBe('manager@example.com');
    });

    const request = httpTestingController.expectOne(
      `${environment.apiUrl}/api/users/me/paypal-email`,
    );
    expect(request.request.method).toBe('GET');
    request.flush({ userId: 'manager-1', paypalEmail: 'manager@example.com' });
  });

  it('updates the PayPal payout email', () => {
    service.updatePaypalEmail('payments@example.com').subscribe((response) => {
      expect(response.paypalEmail).toBe('payments@example.com');
    });

    const request = httpTestingController.expectOne(
      `${environment.apiUrl}/api/users/me/paypal-email`,
    );
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toEqual({ paypalEmail: 'payments@example.com' });
    request.flush({ userId: 'manager-1', paypalEmail: 'payments@example.com' });
  });
});
