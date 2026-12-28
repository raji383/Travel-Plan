import { isPlatformBrowser } from '@angular/common';
import { inject, Injectable, PLATFORM_ID } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, tap } from 'rxjs';

import { environment } from '../../../environments/environment';
import { AuthResponse, LoginRequest, RegisterRequest, RegisterResponse, User } from '../../shared/models/auth';
import { runEffect } from '@angular/core/primitives/signals';

@Injectable({
  providedIn: 'root'
})
export class AuthService {

  private readonly apiUrl = `${environment.apiUrl}/api/auth`;


  constructor(private http: HttpClient) { }

  login(credentials: LoginRequest): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(
      `${this.apiUrl}/login`,
      credentials,
      { withCredentials: true }
    ).pipe(
      tap(response => {

        if (response.token) {
          localStorage.setItem("jwtToken", response.token)
        }
      })
    );
  }

  getMe(): Observable<User> {
    return this.http.get<User>(`${this.apiUrl}/me`);
  }

  register(request: RegisterRequest): Observable<RegisterResponse> {
    return this.http.post<RegisterResponse>(`${this.apiUrl}/register`, request);
  }

  refresh(): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(
      `${this.apiUrl}/refresh`,
      {},
      { withCredentials: true }
    ).pipe(tap(response => {
      if (response.token) {
        localStorage.setItem('jwtToken', response.token);
      }
    }));
  }

  logout(): void {
    this.http.post(`${this.apiUrl}/logout`, {}, { withCredentials: true })
      .subscribe({ error: () => undefined });
    // Subscribe first so the interceptor can attach the current access token to
    // the server logout request, then clear it before the navbar navigates.
    localStorage.removeItem('jwtToken');
  }

  logoutAll(): Observable<void> {
    return this.http.post<void>(`${this.apiUrl}/logout-all`, {}, { withCredentials: true }).pipe(
      tap(() => localStorage.removeItem('jwtToken'))
    );
  }

  getToken(): string | null {
    return localStorage.getItem('jwtToken') ?? null;
  }

  isAuthenticated(): boolean {
    return !!this.getToken();
  }
}
