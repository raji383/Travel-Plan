import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { ManagerTravelerProfile, TravelerStats, TravelAvailability, TravelSubscription } from '../../shared/models/subscription';

@Injectable({ providedIn: 'root' })
export class SubscriptionService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}/api`;

  listMine(): Observable<TravelSubscription[]> {
    return this.http.get<TravelSubscription[]>(`${this.apiUrl}/subscriptions/me`);
  }

  statsMine(): Observable<TravelerStats> {
    return this.http.get<TravelerStats>(`${this.apiUrl}/subscriptions/me/stats`);
  }

  listForTravel(travelId: string): Observable<TravelSubscription[]> {
    return this.http.get<TravelSubscription[]>(`${this.apiUrl}/travels/${encodeURIComponent(travelId)}/subscriptions`);
  }

  getManagerTravelerProfile(travelId: string, travelerId: string): Observable<ManagerTravelerProfile> {
    return this.http.get<ManagerTravelerProfile>(
      `${this.apiUrl}/travels/${encodeURIComponent(travelId)}/subscribers/${encodeURIComponent(travelerId)}/profile`,
    );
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
