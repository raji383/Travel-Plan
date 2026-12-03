
import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import {
    PaymentGateway,
    CreatePaymentGatewayRequest,
    UpdatePaymentGatewayRequest
} from '../../shared/models/payment';

import { environment } from '../../../environments/environment';

@Injectable({
    providedIn: 'root'
})
export class PaymentGatewayService {

    private readonly apiUrl = `${environment.apiUrl}/api/payment-gateway`;

    constructor(private http: HttpClient) { }

    getAllGateways(): Observable<PaymentGateway[]> {
        return this.http.get<PaymentGateway[]>(this.apiUrl);
    }

    getGatewayById(id: string): Observable<PaymentGateway> {
        return this.http.get<PaymentGateway>(`${this.apiUrl}/${id}`);
    }

    createGateway(
        request: CreatePaymentGatewayRequest
    ): Observable<PaymentGateway> {
        return this.http.post<PaymentGateway>(this.apiUrl, request);
    }

    updateGateway(
        id: string,
        request: UpdatePaymentGatewayRequest
    ): Observable<PaymentGateway> {
        return this.http.put<PaymentGateway>(`${this.apiUrl}/${id}`, request);
    }

    deleteGateway(id: string): Observable<void> {
        return this.http.delete<void>(`${this.apiUrl}/${id}`);
    }
}
