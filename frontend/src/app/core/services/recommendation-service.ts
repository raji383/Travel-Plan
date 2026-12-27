import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { PopularDestination } from '../../shared/models/recommendation';

@Injectable({ providedIn: 'root' })
export class RecommendationService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}/api/recommendations`;

  getPopularDestinations(): Observable<PopularDestination[]> {
    return this.http.get<PopularDestination[]>(`${this.apiUrl}/destinations/popular`);
  }
}
