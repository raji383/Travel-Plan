import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { environment } from '../../../environments/environment';
import {
  CreatePaymentGatewayRequest,
  PaymentEnvironment,
  PaymentGateway,
  PaymentProvider,
  UpdatePaymentGatewayRequest,
} from '../../shared/models/payment';
import { PaymentGatewayService } from './payment.service';

describe('PaymentGatewayService', () => {
  let service: PaymentGatewayService;
  let httpTestingController: HttpTestingController;

  const gateway: PaymentGateway = {
    id: 'gateway-id',
    provider: PaymentProvider.PAYPAL,
    displayName: 'PayPal Gateway',
    environment: PaymentEnvironment.SANDBOX,
    enabled: true,
    createdAt: '2026-01-01T10:00:00',
    updatedAt: '2026-01-01T10:00:00',
  };
  const apiUrl = `${environment.apiUrl}/api/payment-gateway`;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(PaymentGatewayService);
    httpTestingController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpTestingController.verify());

  it('gets all payment gateways', () => {
    let response: PaymentGateway[] | undefined;
    service.getAllGateways().subscribe((gateways) => (response = gateways));

    const request = httpTestingController.expectOne(apiUrl);
    expect(request.request.method).toBe('GET');
    request.flush([gateway]);

    expect(response).toEqual([gateway]);
  });

  it('gets a payment gateway by id', () => {
    let response: PaymentGateway | undefined;
    service.getGatewayById(gateway.id).subscribe((result) => (response = result));

    const request = httpTestingController.expectOne(`${apiUrl}/${gateway.id}`);
    expect(request.request.method).toBe('GET');
    request.flush(gateway);

    expect(response).toEqual(gateway);
  });

  it('creates a payment gateway', () => {
    const createRequest: CreatePaymentGatewayRequest = {
      provider: PaymentProvider.PAYPAL,
      displayName: 'PayPal Gateway',
      environment: PaymentEnvironment.SANDBOX,
      enabled: true,
    };
    let response: PaymentGateway | undefined;
    service.createGateway(createRequest).subscribe((result) => (response = result));

    const request = httpTestingController.expectOne(apiUrl);
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(createRequest);
    request.flush(gateway);

    expect(response).toEqual(gateway);
  });

  it('updates a payment gateway', () => {
    const updateRequest: UpdatePaymentGatewayRequest = {
      provider: PaymentProvider.PAYPAL,
      displayName: 'PayPal',
      environment: PaymentEnvironment.PRODUCTION,
      enabled: false,
    };
    const updatedGateway: PaymentGateway = {
      ...gateway,
      ...updateRequest,
    };
    let response: PaymentGateway | undefined;
    service.updateGateway(gateway.id, updateRequest).subscribe((result) => (response = result));

    const request = httpTestingController.expectOne(`${apiUrl}/${gateway.id}`);
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toEqual(updateRequest);
    request.flush(updatedGateway);

    expect(response).toEqual(updatedGateway);
  });

  it('deletes a payment gateway', () => {
    service.deleteGateway(gateway.id).subscribe();

    const request = httpTestingController.expectOne(`${apiUrl}/${gateway.id}`);
    expect(request.request.method).toBe('DELETE');
    request.flush(null, { status: 204, statusText: 'No Content' });
  });
});
