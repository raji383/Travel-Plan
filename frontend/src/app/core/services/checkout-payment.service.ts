import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import {
  CheckoutPayment,
  CreateCheckoutPaymentRequest,
  PaymentStats,
} from '../../shared/models/payment';

@Injectable({ providedIn: 'root' })
export class CheckoutPaymentService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}/api/payments`;

  create(request: CreateCheckoutPaymentRequest): Observable<CheckoutPayment> {
    return this.http.post<CheckoutPayment>(this.apiUrl, request);
  }

  statsMine(): Observable<PaymentStats> {
    return this.http.get<PaymentStats>(`${this.apiUrl}/me/stats`);
  }

  listMine(): Observable<CheckoutPayment[]> {
    return this.http.get<CheckoutPayment[]>(this.apiUrl);
  }

  capture(paymentId: string): Observable<CheckoutPayment> {
    return this.http.post<CheckoutPayment>(
      `${this.apiUrl}/${encodeURIComponent(paymentId)}/confirm`,
      {},
    );
  }
}
