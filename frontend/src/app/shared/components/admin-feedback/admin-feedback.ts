import { DatePipe, DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FeedbackService } from '../../../core/services/feedback.service';
import { Feedback } from '../../models/feedback';

@Component({
  selector: 'app-admin-feedback',
  imports: [DatePipe, DecimalPipe],
  templateUrl: './admin-feedback.html',
  styleUrl: './admin-feedback.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AdminFeedback {
  private readonly feedbackService = inject(FeedbackService);

  protected readonly feedback = signal<Feedback[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal('');
  protected readonly deletingId = signal<string | null>(null);
  protected readonly pendingDelete = signal<Feedback | null>(null);
  protected readonly actionError = signal('');
  protected readonly actionMessage = signal('');
  protected readonly ratingStars = [1, 2, 3, 4, 5] as const;

  protected readonly averageRating = computed(() => {
    const list = this.feedback();
    return list.length ? list.reduce((sum, item) => sum + item.rating, 0) / list.length : 0;
  });

  constructor() {
    this.loadFeedback();
  }

  protected loadFeedback(): void {
    this.loading.set(true);
    this.error.set('');
    this.actionError.set('');
    this.feedbackService.getAdminFeedback().subscribe({
      next: (feedback) => {
        this.feedback.set(feedback);
        this.loading.set(false);
      },
      error: () => {
        this.feedback.set([]);
        this.error.set('We could not load feedback. Please try again.');
        this.loading.set(false);
      },
    });
  }

  protected requestDelete(feedback: Feedback): void {
    if (this.deletingId()) return;
    this.actionError.set('');
    this.actionMessage.set('');
    this.pendingDelete.set(feedback);
  }

  protected cancelDelete(): void {
    if (this.deletingId()) return;
    this.pendingDelete.set(null);
  }

  protected confirmDelete(): void {
    const target = this.pendingDelete();
    if (!target || this.deletingId()) return;

    this.deletingId.set(target.id);
    this.actionError.set('');
    this.actionMessage.set('');
    this.feedbackService.deleteFeedback(target.id).subscribe({
      next: () => {
        this.feedback.update((items) => items.filter((item) => item.id !== target.id));
        this.deletingId.set(null);
        this.pendingDelete.set(null);
        this.actionMessage.set('Feedback deleted.');
      },
      error: () => {
        this.deletingId.set(null);
        this.pendingDelete.set(null);
        this.actionError.set('We could not delete this feedback. Please try again.');
      },
    });
  }

  protected shortId(id: string): string {
    return id.slice(0, 8);
  }
}
