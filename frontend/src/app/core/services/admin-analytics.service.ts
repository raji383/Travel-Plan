import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { AdminPaymentOverview } from '../../shared/models/admin-statistics';

@Injectable({ providedIn: 'root' })
export class AdminAnalyticsService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}/api/payments/admin/overview`;

  getOverview(): Observable<AdminPaymentOverview> {
    return this.http.get<AdminPaymentOverview>(this.apiUrl);
  }
}
