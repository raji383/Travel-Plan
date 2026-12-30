import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { ReportService } from '../../../core/services/report.service';
import { Report, ReportStatus } from '../../models/report';

@Component({
  selector: 'app-admin-reports',
  imports: [DatePipe, ReactiveFormsModule],
  templateUrl: './admin-reports.html',
  styleUrl: './admin-reports.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AdminReports {
  private readonly reportService = inject(ReportService);

  protected readonly statuses: ReportStatus[] = ['PENDING', 'REVIEWED', 'RESOLVED', 'REJECTED'];
  protected readonly filter = signal<ReportStatus | null>(null);
  protected readonly reports = signal<Report[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal('');
  protected readonly actionMessage = signal('');
  protected readonly actionError = signal('');
  protected readonly savingId = signal<string | null>(null);
  protected readonly editingId = signal<string | null>(null);

  protected readonly pendingCount = computed(
    () => this.reports().filter((report) => report.status === 'PENDING').length,
  );

  protected readonly editForm = new FormGroup({
    status: new FormControl<ReportStatus>('PENDING', { nonNullable: true }),
    adminNote: new FormControl('', { nonNullable: true }),
  });

  constructor() {
    this.loadReports();
  }

  protected loadReports(status: ReportStatus | null = this.filter()): void {
    this.filter.set(status);
    this.loading.set(true);
    this.error.set('');
    this.reportService.getAllReports(status ?? undefined).subscribe({
      next: (reports) => {
        this.reports.set(reports);
        this.loading.set(false);
      },
      error: () => {
        this.reports.set([]);
        this.error.set('We could not load reports. Please try again.');
        this.loading.set(false);
      },
    });
  }

  protected startEdit(report: Report): void {
    if (this.savingId()) return;
    this.actionMessage.set('');
    this.actionError.set('');
    this.editForm.reset({ status: report.status, adminNote: report.adminNote ?? '' });
    this.editingId.set(report.id);
  }

  protected cancelEdit(): void {
    if (this.savingId()) return;
    this.editingId.set(null);
  }

  protected save(report: Report): void {
    if (this.savingId()) return;
    const value = this.editForm.getRawValue();
    this.savingId.set(report.id);
    this.actionMessage.set('');
    this.actionError.set('');
    this.reportService
      .updateReportStatus(report.id, {
        status: value.status,
        adminNote: value.adminNote.trim() || null,
      })
      .subscribe({
        next: (updated) => {
          this.reports.update((items) =>
            items.map((item) => (item.id === updated.id ? updated : item)),
          );
          this.savingId.set(null);
          this.editingId.set(null);
          this.actionMessage.set('Report updated.');
        },
        error: () => {
          this.savingId.set(null);
          this.actionError.set('We could not update this report. Please try again.');
        },
      });
  }

  protected shortId(id: string): string {
    return id.slice(0, 8);
  }
}
