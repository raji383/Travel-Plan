import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import {
  PersonalizedRecommendation,
  PopularDestination,
  TravelHistoryEntry,
} from '../../shared/models/recommendation';

@Injectable({ providedIn: 'root' })
export class RecommendationService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = environment.apiUrl + '/api/recommendations';

  getRecommendations(limit = 10): Observable<PersonalizedRecommendation[]> {
    return this.http.get<PersonalizedRecommendation[]>(this.apiUrl, {
      params: { limit },
    });
  }

  getHistory(): Observable<TravelHistoryEntry[]> {
    return this.http.get<TravelHistoryEntry[]>(this.apiUrl + '/history');
  }

  getPopularDestinations(): Observable<PopularDestination[]> {
    return this.http.get<PopularDestination[]>(this.apiUrl + '/destinations/popular');
  }
}
