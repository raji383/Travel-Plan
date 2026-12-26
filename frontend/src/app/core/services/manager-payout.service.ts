import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';

export interface PaypalEmailResponse {
  userId: string;
  paypalEmail: string | null;
}

@Injectable({
  providedIn: 'root',
})
export class ManagerPayoutService {
  private readonly http = inject(HttpClient);
  private readonly payoutUrl = `${environment.apiUrl}/api/users/me/paypal-email`;

  getPaypalEmail(): Observable<PaypalEmailResponse> {
    return this.http.get<PaypalEmailResponse>(this.payoutUrl);
  }

  updatePaypalEmail(paypalEmail: string): Observable<PaypalEmailResponse> {
    return this.http.put<PaypalEmailResponse>(this.payoutUrl, { paypalEmail });
  }
}
