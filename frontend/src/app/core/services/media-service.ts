import { HttpClient } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { environment } from '../../../environments/environment';
import { CreateMedia, MediaResponse } from '../../shared/models/media';
import { Observable } from 'rxjs';

@Service()
export class MediaService {

  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/api/travels/media`;

  create(request: CreateMedia): Observable<MediaResponse[]> {
    return this.http.post<MediaResponse[]>(`${this.baseUrl}`, this.toFormData(request));
  }


  getMediaById(id: string): Observable<MediaResponse> {
    return this.http.get<MediaResponse>(`${environment.apiUrl}/${encodeURIComponent(id)}`);
  }
  getTravelMedia(travelId: string): Observable<MediaResponse[]> {
    return this.http.get<MediaResponse[]>(`${environment.apiUrl}/${encodeURIComponent(travelId)}/images`);

  }


  delete(pubId: string): Observable<MediaResponse> {
    return this.http.delete<MediaResponse>(`${this.baseUrl}/${encodeURIComponent(pubId)}`);
  }



  private toFormData(request: CreateMedia): FormData {
    const formData = new FormData();
    formData.set('travelId', request.travelId);
    request.media.forEach((media) => formData.append('media', media));
    return formData;
  }
}
