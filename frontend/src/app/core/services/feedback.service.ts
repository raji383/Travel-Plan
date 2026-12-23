import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { CreateFeedbackRequest, Feedback } from '../../shared/models/feedback';

@Injectable({ providedIn: 'root' })
export class FeedbackService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}/api/feedback`;

  /** Get the signed-in user's own feedback (GET /api/feedback/me). */
  getMyFeedback(): Observable<Feedback[]> {
    return this.http.get<Feedback[]>(`${this.apiUrl}/me`);
  }

  /** Get feedback for a specific travel (GET /api/feedback/travels/{travelId}). */
  getTravelFeedback(travelId: string): Observable<Feedback[]> {
    return this.http.get<Feedback[]>(
      `${this.apiUrl}/travels/${encodeURIComponent(travelId)}`,
    );
  }

  /** Submit feedback for a travel (POST /api/feedback/travels/{travelId}). */
  createFeedback(travelId: string, request: CreateFeedbackRequest): Observable<Feedback> {
    return this.http.post<Feedback>(
      `${this.apiUrl}/travels/${encodeURIComponent(travelId)}`,
      request,
    );
  }
}
