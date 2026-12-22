import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { TravelAvailability, TravelSubscription } from '../../shared/models/subscription';

@Injectable({ providedIn: 'root' })
export class SubscriptionService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}/api`;

  listMine(): Observable<TravelSubscription[]> {
    return this.http.get<TravelSubscription[]>(`${this.apiUrl}/subscriptions/me`);
  }

  subscribeToTravel(travelId: string): Observable<TravelSubscription> {
    return this.http.post<TravelSubscription>(
      `${this.apiUrl}/travels/${encodeURIComponent(travelId)}/subscriptions`,
      {},
    );
  }

  cancel(id: string): Observable<TravelSubscription> {
    return this.http.post<TravelSubscription>(
      `${this.apiUrl}/subscriptions/${encodeURIComponent(id)}/cancel`,
      {},
    );
  }

  availability(travelId: string): Observable<TravelAvailability> {
    return this.http.get<TravelAvailability>(
      `${this.apiUrl}/travels/${encodeURIComponent(travelId)}/availability`,
    );
  }
}
