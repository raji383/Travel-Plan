import { HttpClient } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { environment } from '../../../environments/environment';
import {
  CreateTransportationRequest,
  TransportationResponse,
} from '../../shared/models/transportation';
import { Observable } from 'rxjs';

@Service()
export class TransportationService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/travels`;

  create(
    request: CreateTransportationRequest,
    travelId: string,
  ): Observable<TransportationResponse> {
    return this.http.post<TransportationResponse>(
      `${this.baseUrl}/${encodeURIComponent(travelId)}/transportations`,
      request,
    );
  }

  update(
    request: CreateTransportationRequest,
    transportationId: string,
  ): Observable<TransportationResponse> {
    return this.http.put<TransportationResponse>(
      `${this.baseUrl}/${encodeURIComponent(transportationId)}/transportations`,
      request,
    );
  }

  delete(transportationId: string): Observable<void> {
    return this.http.delete<void>(
      `${this.baseUrl}/${encodeURIComponent(transportationId)}/transportations`,
    );
  }
}
