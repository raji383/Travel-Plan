import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { environment } from '../../../environments/environment';
import {
  ChangeTravelStatusRequest,
  CreateTravelRequest,
  DiscountResponse,
  PopularDestination,
  TravelDetailResponse,
  TravelResponse,
  travelSearchParams,
  TravelSummaryDto,
  TravelSuggestionDto,
  UpdateDiscountRequest,
  UpdateTravelRequest,
} from '../../shared/models/travel';
import { Observable } from 'rxjs';
import { PageResponse } from '../../shared/models/pageResponse';

@Service()
export class TravelService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/travels`;

  search(params: travelSearchParams = {}): Observable<PageResponse<TravelSummaryDto>> {
    let httpParams = new HttpParams();
    const { ...filters } = params;

    for (const [key, value] of Object.entries(filters)) {
      if (value !== undefined && value !== null && value !== '') {
        httpParams = httpParams.set(key, String(value));
      }
    }
    return this.http.get<PageResponse<TravelSummaryDto>>(this.baseUrl, { params: httpParams });
  }

  suggestions(query: string): Observable<TravelSuggestionDto[]> {
    return this.http.get<TravelSuggestionDto[]>(`${this.baseUrl}/suggestions`, {
      params: new HttpParams().set('q', query),
    });
  }

  getPopularDestinations(): Observable<PopularDestination[]> {
    return this.http.get<PopularDestination[]>(`${this.baseUrl}/destinations/popular`);
  }

  getTravelById(id: string): Observable<TravelDetailResponse> {
    return this.http.get<TravelDetailResponse>(`${this.baseUrl}/${encodeURIComponent(id)}`);
  }

  create(request: CreateTravelRequest): Observable<TravelResponse> {
    return this.http.post<TravelResponse>(this.baseUrl, request);
  }

  update(id: string, request: UpdateTravelRequest): Observable<TravelResponse> {
    return this.http.put<TravelResponse>(`${this.baseUrl}/${encodeURIComponent(id)}`, request);
  }

  delete(id: string): Observable<string> {
    return this.http.delete(`${this.baseUrl}/${encodeURIComponent(id)}`, { responseType: 'text' });
  }

  cancel(id: string): Observable<string> {
    return this.http.post(
      `${this.baseUrl}/${encodeURIComponent(id)}/cancel`,
      {},
      { responseType: 'text' },
    );
  }

  changeStatus(id: string, request: ChangeTravelStatusRequest): Observable<string> {
    return this.http.patch(`${this.baseUrl}/${encodeURIComponent(id)}/status`, request, {
      responseType: 'text',
    });
  }

  discountTravel(id: string, request: UpdateDiscountRequest): Observable<DiscountResponse> {
    return this.http.patch<DiscountResponse>(
      `${this.baseUrl}/${encodeURIComponent(id)}/discount`,
      request,
    );
  }
}
