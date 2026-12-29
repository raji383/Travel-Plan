import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { environment } from '../../../environments/environment';
import {
  CheckoutPaymentMethod,
  CreateCheckoutPaymentRequest,
  PaymentProvider,
} from '../../shared/models/payment';
import { CheckoutPaymentService } from './checkout-payment.service';

describe('CheckoutPaymentService', () => {
  let service: CheckoutPaymentService;
  let http: HttpTestingController;
  const apiUrl = `${environment.apiUrl}/api/payments`;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(CheckoutPaymentService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('creates a PayPal card payment for the selected subscription', () => {
    const requestBody: CreateCheckoutPaymentRequest = {
      subscriptionId: 'subscription-1',
      method: CheckoutPaymentMethod.CARD,
      provider: PaymentProvider.PAYPAL,
    };

    service.create(requestBody).subscribe();

    const request = http.expectOne(apiUrl);
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(requestBody);
    request.flush({ id: 'payment-1', approveUrl: 'https://paypal.test/checkout' });
  });

  it('confirms the payment after the PayPal approval redirect', () => {
    service.capture('payment 1').subscribe();

    const request = http.expectOne(`${apiUrl}/payment%201/confirm`);
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({});
    request.flush({ id: 'payment 1', status: 'SUCCEEDED' });
  });

  it('loads the signed-in traveler captured-payment method summary', () => {
    service.statsMine().subscribe();
    const request = http.expectOne(`${apiUrl}/me/stats`);
    expect(request.request.method).toBe('GET');
    request.flush({ preferredPaymentMethod: 'CARD' });
  });
});
