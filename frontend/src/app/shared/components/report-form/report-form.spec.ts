import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { ReportService } from '../../../core/services/report.service';
import { Report } from '../../models/report';
import { ReportForm } from './report-form';

describe('ReportForm', () => {
  let fixture: ComponentFixture<ReportForm>;
  let component: ReportForm;
  const reportService = { createReport: vi.fn() };

  const report: Report = {
    id: 'report-1',
    reporterId: 'traveler-1',
    targetType: 'TRAVEL',
    targetId: 'travel-1',
    description: 'Problem.',
    status: 'PENDING',
    adminNote: null,
    reviewedBy: null,
    createdAt: '2026-12-29T10:00:00Z',
    updatedAt: '2026-12-29T10:00:00Z',
  };

  beforeEach(async () => {
    reportService.createReport.mockReset().mockReturnValue(of(report));

    await TestBed.configureTestingModule({
      imports: [ReportForm],
      providers: [{ provide: ReportService, useValue: reportService }],
    }).compileComponents();

    fixture = TestBed.createComponent(ReportForm);
    fixture.componentRef.setInput('targetType', 'TRAVEL');
    fixture.componentRef.setInput('targetId', 'travel-1');
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('opens the form and validates empty descriptions', () => {
    const element = fixture.nativeElement as HTMLElement;
    element.querySelector<HTMLButtonElement>('.report-trigger')?.click();
    fixture.detectChanges();
    expect(element.querySelector('.report-form')).not.toBeNull();

    component['submit']();
    fixture.detectChanges();
    expect(component['error']()).toBe('Please describe the issue.');
    expect(reportService.createReport).not.toHaveBeenCalled();
  });

  it('submits a report and shows confirmation', () => {
    const element = fixture.nativeElement as HTMLElement;
    element.querySelector<HTMLButtonElement>('.report-trigger')?.click();
    fixture.detectChanges();
    const textarea = element.querySelector<HTMLTextAreaElement>('textarea')!;
    textarea.value = 'Problem.';
    textarea.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    element.querySelector<HTMLButtonElement>('.report-submit')?.click();
    fixture.detectChanges();

    expect(reportService.createReport).toHaveBeenCalledWith({
      targetType: 'TRAVEL',
      targetId: 'travel-1',
      description: 'Problem.',
    });
    expect(component['message']()).toContain('Report submitted');
    expect(element.querySelector('.report-form')).toBeNull();
  });

  it('cancels and surfaces backend errors', () => {
    const element = fixture.nativeElement as HTMLElement;
    element.querySelector<HTMLButtonElement>('.report-trigger')?.click();
    fixture.detectChanges();
    element.querySelector<HTMLButtonElement>('.report-cancel')?.click();
    fixture.detectChanges();
    expect(element.querySelector('.report-form')).toBeNull();

    reportService.createReport.mockReturnValueOnce(
      throwError(() => ({ error: { message: 'Not allowed.' } })),
    );
    component['description'].setValue('Bad.');
    component['open'].set(true);
    fixture.detectChanges();
    element.querySelector<HTMLButtonElement>('.report-submit')?.click();
    fixture.detectChanges();
    expect(component['error']()).toBe('Not allowed.');

    reportService.createReport.mockReturnValueOnce(throwError(() => new Error('fail')));
    component['submit']();
    fixture.detectChanges();
    expect(component['error']()).toBe('We could not submit your report. Please try again.');
  });
});
