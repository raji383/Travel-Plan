import { ChangeDetectionStrategy, Component, inject, input, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { ReportService } from '../../../core/services/report.service';
import { ReportTargetType } from '../../models/report';

@Component({
  selector: 'app-report-form',
  imports: [ReactiveFormsModule],
  templateUrl: './report-form.html',
  styleUrl: './report-form.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ReportForm {
  private readonly reportService = inject(ReportService);

  readonly targetType = input.required<ReportTargetType>();
  readonly targetId = input.required<string>();
  readonly subject = input('this item');

  protected readonly open = signal(false);
  protected readonly submitting = signal(false);
  protected readonly error = signal('');
  protected readonly message = signal('');
  protected readonly descriptionMaxLength = 5000;
  protected readonly description = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.maxLength(this.descriptionMaxLength)],
  });

  protected toggle(): void {
    this.open.update((value) => !value);
    this.error.set('');
    this.message.set('');
  }

  protected cancel(): void {
    if (this.submitting()) return;
    this.open.set(false);
    this.description.reset('');
    this.error.set('');
  }

  protected submit(): void {
    if (this.submitting()) return;
    const text = this.description.value.trim();
    if (!text) {
      this.error.set('Please describe the issue.');
      return;
    }
    if (text.length > this.descriptionMaxLength) {
      this.error.set(`Description cannot exceed ${this.descriptionMaxLength} characters.`);
      return;
    }

    this.submitting.set(true);
    this.error.set('');
    this.message.set('');
    this.reportService
      .createReport({
        targetType: this.targetType(),
        targetId: this.targetId(),
        description: text,
      })
      .subscribe({
        next: () => {
          this.submitting.set(false);
          this.open.set(false);
          this.description.reset('');
          this.message.set('Report submitted. An admin will review it.');
        },
        error: (err) => {
          this.submitting.set(false);
          const backendMessage = err?.error?.message;
          this.error.set(
            typeof backendMessage === 'string' && backendMessage.trim()
              ? backendMessage
              : 'We could not submit your report. Please try again.',
          );
        },
      });
  }
}
