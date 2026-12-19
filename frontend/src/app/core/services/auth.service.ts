import { isPlatformBrowser } from '@angular/common';
import { inject, Injectable, PLATFORM_ID } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, tap } from 'rxjs';

import { environment } from '../../../environments/environment';
import { AuthResponse, LoginRequest, RegisterRequest, RegisterResponse } from '../../shared/models/auth';

@Injectable({
    providedIn: 'root'
})
export class AuthService {

    private readonly apiUrl = `${environment.apiUrl}/api/auth`;



    constructor(private http: HttpClient) { }

    login(credentials: LoginRequest): Observable<AuthResponse> {
        return this.http.post<AuthResponse>(
            `${this.apiUrl}/login`,
            credentials
        ).pipe(
            tap(response => {
              console.log("11111111111111111111111111111111111111111111111111111",response);

                if (response.token) {
                    localStorage.setItem("jwtToken",response.token)
                }
            })
        );
    }

    register(request: RegisterRequest): Observable<RegisterResponse> {
        return this.http.post<RegisterResponse>(`${this.apiUrl}/register`, request);
    }

    logout(): void {
        localStorage.removeItem('jwtToken');
    }

    getToken(): string | null {
        return localStorage.getItem('jwtToken') ?? null;
    }

    isAuthenticated(): boolean {
        return !!this.getToken();
    }
}
