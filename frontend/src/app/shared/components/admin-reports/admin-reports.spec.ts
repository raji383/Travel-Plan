import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { ReportService } from '../../../core/services/report.service';
import { Report } from '../../models/report';
import { AdminReports } from './admin-reports';

describe('AdminReports', () => {
  let fixture: ComponentFixture<AdminReports>;
  let component: AdminReports;
  const reportService = {
    getAllReports: vi.fn(),
    updateReportStatus: vi.fn(),
  };

  const report: Report = {
    id: 'report-1',
    reporterId: 'traveler-1',
    targetType: 'TRAVEL',
    targetId: 'travel-1',
    description: 'Incorrect travel details.',
    status: 'PENDING',
    adminNote: null,
    reviewedBy: null,
    createdAt: '2026-12-29T10:00:00Z',
    updatedAt: '2026-12-29T10:00:00Z',
  };

  beforeEach(async () => {
    reportService.getAllReports.mockReset().mockReturnValue(of([report]));
    reportService.updateReportStatus.mockReset().mockReturnValue(of({
      ...report,
      status: 'RESOLVED',
      adminNote: 'Fixed.',
    }));

    await TestBed.configureTestingModule({
      imports: [AdminReports],
      providers: [{ provide: ReportService, useValue: reportService }],
    }).compileComponents();

    fixture = TestBed.createComponent(AdminReports);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('lists reports with summary metrics', () => {
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Incorrect travel details.');
    expect(text).toContain('Total reports');
    expect(text).toContain('Pending review');
    expect(component['pendingCount']()).toBe(1);
  });

  it('filters reports by status', () => {
    const button = [...(fixture.nativeElement as HTMLElement).querySelectorAll<HTMLButtonElement>('.filters button')]
      .find((item) => item.textContent?.trim() === 'PENDING');
    button?.click();
    fixture.detectChanges();

    expect(reportService.getAllReports).toHaveBeenLastCalledWith('PENDING');
  });

  it('shows loading, error and empty states', () => {
    reportService.getAllReports
      .mockReturnValueOnce(throwError(() => new Error('unavailable')))
      .mockReturnValueOnce(of([]));

    const errorFixture = TestBed.createComponent(AdminReports);
    errorFixture.detectChanges();
    expect((errorFixture.nativeElement as HTMLElement).textContent).toContain('We could not load reports');

    const emptyFixture = TestBed.createComponent(AdminReports);
    emptyFixture.detectChanges();
    expect((emptyFixture.nativeElement as HTMLElement).textContent).toContain('No reports');
  });

  it('updates a report status and admin note', () => {
    const element = fixture.nativeElement as HTMLElement;
    element.querySelector<HTMLButtonElement>('.actions button')?.click();
    fixture.detectChanges();

    const select = element.querySelector<HTMLSelectElement>('.edit-form select')!;
    select.value = 'RESOLVED';
    select.dispatchEvent(new Event('change'));
    const textarea = element.querySelector<HTMLTextAreaElement>('.edit-form textarea')!;
    textarea.value = 'Fixed.';
    textarea.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    element.querySelector<HTMLButtonElement>('.edit-form .btn-primary')?.click();
    fixture.detectChanges();

    expect(reportService.updateReportStatus).toHaveBeenCalledWith('report-1', {
      status: 'RESOLVED',
      adminNote: 'Fixed.',
    });
    expect(component['reports']()[0].status).toBe('RESOLVED');
    expect(element.textContent).toContain('Report updated.');
  });

  it('cancels editing and surfaces update errors', () => {
    const element = fixture.nativeElement as HTMLElement;
    element.querySelector<HTMLButtonElement>('.actions button')?.click();
    fixture.detectChanges();
    element.querySelector<HTMLButtonElement>('.edit-form .btn-secondary')?.click();
    fixture.detectChanges();
    expect(element.querySelector('.edit-form')).toBeNull();

    reportService.updateReportStatus.mockReturnValueOnce(throwError(() => new Error('denied')));
    element.querySelector<HTMLButtonElement>('.actions button')?.click();
    fixture.detectChanges();
    element.querySelector<HTMLButtonElement>('.edit-form .btn-primary')?.click();
    fixture.detectChanges();
    expect(element.textContent).toContain('We could not update this report');
  });
});
