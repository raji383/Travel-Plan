import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';

import {
    CreateReportRequest,
    ManagerReportCountResponse,
    Report,
    ReportStatus,
    UpdateReportStatusRequest,
} from '../../shared/models/report';

@Injectable({ providedIn: 'root' })
export class ReportService {
    private readonly http = inject(HttpClient);
    private readonly apiUrl = `${environment.apiUrl}/api/reports`;

    // Traveler: create a report
    createReport(request: CreateReportRequest): Observable<Report> {
        return this.http.post<Report>(this.apiUrl, request);
    }

    // Traveler: get own reports
    getMyReports(): Observable<Report[]> {
        return this.http.get<Report[]>(`${this.apiUrl}/my`);
    }

    // Admin: get all reports, optionally filtered by status
    getAllReports(status?: ReportStatus): Observable<Report[]> {
        return this.http.get<Report[]>(this.apiUrl, {
            params: status ? { status } : {},
        });
    }

    // Admin: update report status and note
    updateReportStatus(
        reportId: string,
        request: UpdateReportStatusRequest,
    ): Observable<Report> {
        return this.http.patch<Report>(
            `${this.apiUrl}/${encodeURIComponent(reportId)}/status`,
            request,
        );
    }

    // Manager: get aggregate report count
    getManagerReportCount(): Observable<ManagerReportCountResponse> {
        return this.http.get<ManagerReportCountResponse>(
            `${this.apiUrl}/manager/count`,
        );
    }
}