import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import {
  CheckoutPayment,
  CreateCheckoutPaymentRequest,
} from '../../shared/models/payment';

@Injectable({ providedIn: 'root' })
export class CheckoutPaymentService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}/api/payments`;

  create(request: CreateCheckoutPaymentRequest): Observable<CheckoutPayment> {
    return this.http.post<CheckoutPayment>(this.apiUrl, request);
  }

  capture(paymentId: string): Observable<CheckoutPayment> {
    return this.http.post<CheckoutPayment>(
      `${this.apiUrl}/${encodeURIComponent(paymentId)}/confirm`,
      {},
    );
  }
}
