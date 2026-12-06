import { HttpClient } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { environment } from '../../../environments/environment';
import { Observable } from 'rxjs';
import { CreateDestinationRequest, DestinationResponse } from '../../shared/models/destination';

@Service()
export class DestinationService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/travels`;

  create(request: CreateDestinationRequest, travelId: string): Observable<DestinationResponse> {
    return this.http.post<DestinationResponse>(
      `${this.baseUrl}/${encodeURIComponent(travelId)}/destinations`,
      request,
    );
  }

  update(
    request: CreateDestinationRequest,
    destinationId: string,
  ): Observable<DestinationResponse> {
    return this.http.put<DestinationResponse>(
      `${this.baseUrl}/${encodeURIComponent(destinationId)}/destinations`,
      request,
    );
  }

  delete(destinationId: string): Observable<void> {
    return this.http.delete<void>(
      `${this.baseUrl}/${encodeURIComponent(destinationId)}/destinations`,
    );
  }
}
