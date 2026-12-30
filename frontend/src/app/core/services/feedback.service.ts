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

  /** Get feedback for travels owned by the signed-in manager (GET /api/feedback/manager). */
  getManagerFeedback(): Observable<Feedback[]> {
    return this.http.get<Feedback[]>(`${this.apiUrl}/manager`);
  }

  getManagerTravelerFeedback(travelerId: string): Observable<Feedback[]> {
    return this.http.get<Feedback[]>(
      `${this.apiUrl}/manager/travelers/${encodeURIComponent(travelerId)}`,
    );
  }

  /** Get all feedback for administrators (GET /api/feedback/admin). */
  getAdminFeedback(): Observable<Feedback[]> {
    return this.http.get<Feedback[]>(`${this.apiUrl}/admin`);
  }

  /** Moderate/delete a feedback entry as an administrator (DELETE /api/feedback/{id}). */
  deleteFeedback(feedbackId: string): Observable<void> {
    return this.http.delete<void>(
      `${this.apiUrl}/${encodeURIComponent(feedbackId)}`,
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
