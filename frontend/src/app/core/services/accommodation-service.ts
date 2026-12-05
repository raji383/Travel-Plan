import { HttpClient } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { environment } from '../../../environments/environment';
import { AccommodationResponse, CreateAccommodationRequest } from '../../shared/models/accommodation';
import { Observable } from 'rxjs';

@Service()
export class AccommodationService {



  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/travels`;


  create(request: CreateAccommodationRequest, travelId: string): Observable<AccommodationResponse> {
    return this.http.post<AccommodationResponse>(`${this.baseUrl}/${encodeURIComponent(travelId)}/accommodations`, (request));
  }


  update(request: CreateAccommodationRequest, accommodationId: string): Observable<AccommodationResponse> {
    return this.http.put<AccommodationResponse>(`${this.baseUrl}/${encodeURIComponent(accommodationId)}/accommodations`, (request));
  }



  delete(accommodationId: string): Observable<void> {
    return this.http.post<void>(`${this.baseUrl}/${encodeURIComponent(accommodationId)}/accommodations`, {});
  }


}
