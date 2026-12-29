import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { environment } from '../../../environments/environment';
import { ManagerEarningsResponse, ManagerRatingsResponse, ManagerStats, PublicManagerProfile } from '../../shared/models/manager';
import { TravelResponse } from '../../shared/models/travel';

@Injectable({ providedIn: 'root' })
export class ManagerService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}/api`;

  getProfile(id: string) {
    return this.http.get<PublicManagerProfile>(`${this.apiUrl}/users/${id}/public-profile`);
  }

  getStats(id: string) {
    return this.http.get<ManagerStats>(`${this.apiUrl}/managers/${id}/stats`);
  }

  getMyTravels() {
    return this.http.get<TravelResponse[]>(`${this.apiUrl}/managers/me/travels`);
  }

  getMyEarnings() {
    return this.http.get<ManagerEarningsResponse>(`${this.apiUrl}/payments/earnings/me`);
  }

  getRatings(id: string, page = 0, size = 10) {
    return this.http.get<ManagerRatingsResponse>(
      `${this.apiUrl}/feedback/managers/${id}/ratings?page=${page}&size=${size}`,
    );
  }
}
