import { HttpClient } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { environment } from '../../../environments/environment';
import { ActivityResponse, CreateActivityRequest } from '../../shared/models/activity';
import { Observable } from 'rxjs';

@Service()
export class ActivityService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/travels`;

  create(request: CreateActivityRequest, destinationId: string): Observable<ActivityResponse> {
    return this.http.post<ActivityResponse>(
      `${this.baseUrl}/${encodeURIComponent(destinationId)}/activities`,
      request,
    );
  }

  update(request: CreateActivityRequest, activityId: string): Observable<ActivityResponse> {
    return this.http.put<ActivityResponse>(
      `${this.baseUrl}/${encodeURIComponent(activityId)}/activities`,
      request,
    );
  }

  delete(activityId: string): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${encodeURIComponent(activityId)}/activities`);
  }
}
