import { DatePipe, DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { catchError, forkJoin, map, of } from 'rxjs';
import { FeedbackService } from '../../core/services/feedback.service';
import { TravelService } from '../../core/services/travel-service';
import { ReportService } from '../../core/services/report.service';
import { Feedback } from '../../shared/models/feedback';

interface TravelReviewGroup {
  travelId: string;
  title: string;
  reviews: Feedback[];
  average: number;
}

@Component({
  selector: 'app-manager-dashboard',
  imports: [DatePipe, DecimalPipe, RouterLink],
  templateUrl: './manager-dashboard.html',
  styleUrl: './manager-dashboard.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ManagerDashboard {
  private readonly feedbackService = inject(FeedbackService);
  private readonly travelService = inject(TravelService);
  private readonly reportService = inject(ReportService);

  protected readonly reportCount = signal(0);

  protected readonly feedback = signal<Feedback[]>([]);
  protected readonly travelTitles = signal<Record<string, string>>({});
  protected readonly loading = signal(true);
  protected readonly error = signal('');
  protected readonly ratingStars = [1, 2, 3, 4, 5] as const;

  protected readonly averageRating = computed(() => {
    const list = this.feedback();
    return list.length ? list.reduce((sum, item) => sum + item.rating, 0) / list.length : 0;
  });

  protected readonly groups = computed<TravelReviewGroup[]>(() => {
    const byTravel = new Map<string, Feedback[]>();
    for (const item of this.feedback()) {
      const reviews = byTravel.get(item.travelId) ?? [];
      reviews.push(item);
      byTravel.set(item.travelId, reviews);
    }

    return [...byTravel.entries()]
      .map(([travelId, reviews]) => {
        const sorted = [...reviews].sort((a, b) => b.createdAt.localeCompare(a.createdAt));
        return {
          travelId,
          title: this.travelTitles()[travelId] ?? `Travel ${travelId.slice(0, 8)}`,
          reviews: sorted,
          average: sorted.reduce((sum, item) => sum + item.rating, 0) / sorted.length,
        };
      })
      .sort((a, b) => b.reviews[0].createdAt.localeCompare(a.reviews[0].createdAt));
  });

  constructor() {
    this.loadFeedback();
    this.loadReportCount();
  }

  protected loadReportCount(): void {
    this.reportService.getManagerReportCount().subscribe({
      next: (response) => this.reportCount.set(response.reportCount),
      error: () => this.reportCount.set(0),
    });
  }

  protected loadFeedback(): void {
    this.loading.set(true);
    this.error.set('');
    this.feedbackService.getManagerFeedback().subscribe({
      next: (feedback) => {
        this.feedback.set(feedback);
        this.loading.set(false);
        this.loadTravelTitles(feedback);
      },
      error: () => {
        this.feedback.set([]);
        this.travelTitles.set({});
        this.error.set('We could not load your feedback. Please try again.');
        this.loading.set(false);
      },
    });
  }

  protected shortId(id: string): string {
    return id.slice(0, 8);
  }

  private loadTravelTitles(feedback: Feedback[]): void {
    const ids = [...new Set(feedback.map((item) => item.travelId))];
    if (!ids.length) {
      this.travelTitles.set({});
      return;
    }

    forkJoin(
      ids.map((id) =>
        this.travelService.getTravelById(id).pipe(
          map((travel) => [id, travel.title] as const),
          catchError(() => of([id, `Travel ${id.slice(0, 8)}`] as const)),
        ),
      ),
    ).subscribe((entries) => {
      this.travelTitles.set(Object.fromEntries(entries));
    });
  }
}
