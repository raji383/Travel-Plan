import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { environment } from '../../../environments/environment';
import { ReportService } from './report.service';
import {
  CreateReportRequest,
  ManagerReportCountResponse,
  Report,
  UpdateReportStatusRequest,
} from '../../shared/models/report';

describe('ReportService', () => {
  let service: ReportService;
  let http: HttpTestingController;

  const apiUrl = `${environment.apiUrl}/api/reports`;

  const report: Report = {
    id: 'report-1',
    reporterId: 'traveler-1',
    targetType: 'TRAVEL',
    targetId: 'travel-1',
    description: 'The travel details were incorrect.',
    status: 'PENDING',
    adminNote: null,
    reviewedBy: null,
    createdAt: '2026-12-29T10:00:00Z',
    updatedAt: '2026-12-29T10:00:00Z',
  };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    });

    service = TestBed.inject(ReportService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('creates a report', () => {
    const payload: CreateReportRequest = {
      targetType: 'TRAVEL',
      targetId: 'travel-1',
      description: 'The travel details were incorrect.',
    };

    service.createReport(payload).subscribe();

    const request = http.expectOne(apiUrl);

    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(payload);

    request.flush(report);
  });

  it('gets the current user reports', () => {
    service.getMyReports().subscribe();

    const request = http.expectOne(`${apiUrl}/my`);

    expect(request.request.method).toBe('GET');

    request.flush([report]);
  });

  it('gets all reports without a status filter', () => {
    service.getAllReports().subscribe();

    const request = http.expectOne(apiUrl);

    expect(request.request.method).toBe('GET');

    request.flush([report]);
  });

  it('filters reports by status', () => {
    service.getAllReports('PENDING').subscribe();

    const request = http.expectOne(
      `${apiUrl}?status=PENDING`,
    );

    expect(request.request.method).toBe('GET');

    request.flush([report]);
  });

  it('updates a report status', () => {
    const payload: UpdateReportStatusRequest = {
      status: 'REVIEWED',
      adminNote: 'Under investigation.',
    };

    service.updateReportStatus('report-1', payload).subscribe();

    const request = http.expectOne(
      `${apiUrl}/report-1/status`,
    );

    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual(payload);

    request.flush({
      ...report,
      status: 'REVIEWED',
      adminNote: 'Under investigation.',
    });
  });

  it('gets the manager report count', () => {
    const response: ManagerReportCountResponse = {
      reportCount: 7,
    };

    service.getManagerReportCount().subscribe((result) => {
      expect(result.reportCount).toBe(7);
    });

    const request = http.expectOne(
      `${apiUrl}/manager/count`,
    );

    expect(request.request.method).toBe('GET');

    request.flush(response);
  });
});