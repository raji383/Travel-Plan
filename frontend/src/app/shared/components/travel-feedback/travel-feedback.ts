import { ChangeDetectionStrategy, Component, computed, inject, input, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { FormControl, Validators } from '@angular/forms';
import { takeUntilDestroyed, toObservable } from '@angular/core/rxjs-interop';
import { catchError, of, switchMap } from 'rxjs';
import { HttpErrorResponse } from '@angular/common/http';
import { FeedbackService } from '../../../core/services/feedback.service';
import { SubscriptionService } from '../../../core/services/subscription.service';
import { CreateFeedbackRequest, Feedback, FeedbackRating } from '../../models/feedback';
import { TravelDetailResponse, TravelStatus } from '../../models/travel';
import { TravelSubscription } from '../../models/subscription';

@Component({
  selector: 'app-travel-feedback',
  imports: [DatePipe, DecimalPipe],
  templateUrl: './travel-feedback.html',
  styleUrl: './travel-feedback.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class TravelFeedback {
  private readonly feedbackService = inject(FeedbackService);
  private readonly subscriptionService = inject(SubscriptionService);

  readonly travel = input.required<TravelDetailResponse>();
  readonly canEdit = input(false);
  /** Whether the signed-in user may view every review for this travel. */
  readonly canViewFeedback = input(false);
  readonly userRole = input('');

  protected readonly travelFeedback = signal<Feedback[]>([]);
  protected readonly feedbackLoading = signal(false);
  protected readonly feedbackLoadError = signal(false);
  protected readonly feedbackBusy = signal(false);
  private readonly feedbackRefreshTick = signal(0);
  protected readonly feedbackError = signal('');
  protected readonly feedbackMessage = signal('');
  protected readonly myFeedback = signal<Feedback | null>(null);
  protected readonly ratingSelected = signal<FeedbackRating | null>(null);
  protected readonly showFeedbackForm = signal(false);
  protected readonly commentMaxLength = 2000;
  protected readonly feedbackComment = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.maxLength(this.commentMaxLength)],
  });

  /** The signed-in traveler's own subscriptions, loaded for eligibility checks. */
  protected readonly subscriptions = signal<TravelSubscription[]>([]);

  protected readonly ratingStars: FeedbackRating[] = [1, 2, 3, 4, 5];
  protected readonly ratingWords = ['Tap a star', 'Poor', 'Fair', 'Good', 'Very good', 'Excellent'];

  private readonly mayReview = computed(() => {
    const t = this.travel();
    if (this.canEdit() || this.canViewFeedback()) return false;
    if (this.userRole() !== 'TRAVELER') return false;
    if (t.status === TravelStatus.CANCELLED) return false;
    const today = new Date();
    today.setHours(0, 0, 0, 0);
    const endDate = new Date(t.endDate);
    endDate.setHours(0, 0, 0, 0);
    if (endDate >= today) return false;
    return this.subscriptions().some((s) => s.travelId === t.id && s.status === 'CONFIRMED');
  });

  /** Whether the signed-in traveler can submit feedback for this travel. */
  protected readonly canGiveFeedback = computed(() => this.mayReview() && !this.myFeedback());

  protected readonly averageRating = computed(() => {
    const list = this.travelFeedback();
    return list.length ? list.reduce((n, f) => n + f.rating, 0) / list.length : 0;
  });

  constructor() {
    // Load the signed-in user's subscriptions for feedback eligibility checks.
    this.subscriptionService.listMine().subscribe({
      next: (subs) => this.subscriptions.set(subs),
      error: () => this.subscriptions.set([]),
    });

    // Load the traveller's own feedback for this travel.
    toObservable(computed(() => ({ id: this.travel().id, mayReview: this.mayReview() })))
      .pipe(
        switchMap(({ id, mayReview }) => {
          if (!mayReview) {
            this.myFeedback.set(null);
            return of(null);
          }
          return this.feedbackService.getMyFeedback().pipe(
            catchError(() => of([] as Feedback[])),
          ).pipe(
            switchMap((feedback) => {
              const own = feedback.find((f) => f.travelId === id) ?? null;
              this.myFeedback.set(own);
              return of(null);
            }),
          );
        }),
        takeUntilDestroyed(),
      )
      .subscribe();

    // Load the reviews list for users who can view feedback (managers/admins).
    toObservable(computed(() => ({
      id: this.travel().id,
      canViewFeedback: this.canViewFeedback(),
      tick: this.feedbackRefreshTick(),
    })))
      .pipe(
        switchMap(({ id, canViewFeedback }) => {
          if (!canViewFeedback) {
            this.travelFeedback.set([]);
            this.feedbackLoading.set(false);
            this.feedbackLoadError.set(false);
            return of(null);
          }
          this.feedbackLoading.set(true);
          this.feedbackLoadError.set(false);
          return this.feedbackService.getTravelFeedback(id).pipe(
            catchError(() => {
              this.feedbackLoadError.set(true);
              return of([] as Feedback[]);
            }),
          );
        }),
        takeUntilDestroyed(),
      )
      .subscribe((feedback) => {
        if (feedback) {
          this.travelFeedback.set(feedback);
        }
        this.feedbackLoading.set(false);
      });
  }

  protected retryFeedback(): void {
    this.feedbackRefreshTick.update((n) => n + 1);
  }

  protected selectRating(rating: FeedbackRating): void {
    if (this.feedbackBusy()) return;
    this.ratingSelected.set(rating);
    this.feedbackError.set('');
  }

  protected isRatingSelected(rating: FeedbackRating): boolean {
    return this.ratingSelected() === rating;
  }

  protected onFeedbackInput(event: Event): void {
    const target = event.target as HTMLTextAreaElement | null;
    if (target) {
      this.feedbackComment.setValue(target.value);
    }
    this.feedbackError.set('');
  }

  protected submitFeedback(): void {
    const travel = this.travel();
    if (!travel || !this.canGiveFeedback() || this.feedbackBusy()) return;

    const rating = this.ratingSelected();
    const comment = this.feedbackComment.value.trim();
    if (!rating) {
      this.feedbackError.set('Please select a rating.');
      return;
    }
    if (!comment) {
      this.feedbackError.set('Please add a comment.');
      return;
    }
    if (comment.length > this.commentMaxLength) {
      this.feedbackError.set(`Comment cannot exceed ${this.commentMaxLength} characters.`);
      return;
    }

    // Find the confirmed subscription for this travel.
    const subscription = this.subscriptions().find(
      (s) => s.travelId === travel.id && s.status === 'CONFIRMED',
    );
    if (!subscription) {
      this.feedbackError.set('You need a confirmed subscription to submit feedback.');
      return;
    }

    this.feedbackBusy.set(true);
    this.feedbackError.set('');
    this.feedbackMessage.set('');

    const request: CreateFeedbackRequest = {
      subscriptionId: subscription.id,
      rating,
      comment,
    };

    this.feedbackService.createFeedback(travel.id, request).subscribe({
      next: (created) => {
        this.feedbackBusy.set(false);
        this.myFeedback.set(created);
        this.showFeedbackForm.set(false);
        this.feedbackComment.setValue('');
        this.ratingSelected.set(null);
        this.feedbackMessage.set('Thank you for your feedback!');
      },
      error: (error: HttpErrorResponse) => {
        this.feedbackBusy.set(false);
        if (error.status === 409) {
          this.feedbackError.set('You have already submitted feedback for this travel.');
          this.myFeedback.set(null); // will be refreshed on next load
        } else if (error.status === 400) {
          this.feedbackError.set('This travel is not open for feedback.');
        } else if (error.status === 403) {
          this.feedbackError.set('You are not allowed to submit feedback for this travel.');
        } else {
          this.feedbackError.set('We could not submit your feedback. Please try again.');
        }
      },
    });
  }

  protected cancelFeedbackForm(): void {
    this.showFeedbackForm.set(false);
    this.feedbackComment.setValue('');
    this.ratingSelected.set(null);
    this.feedbackError.set('');
  }

  protected toggleFeedbackForm(): void {
    if (!this.canGiveFeedback()) return;
    this.showFeedbackForm.update((v) => !v);
    if (this.showFeedbackForm()) {
      this.feedbackError.set('');
      this.feedbackMessage.set('');
    }
  }

  protected plural(n: number, one: string, many = `${one}s`): string {
    return `${n} ${n === 1 ? one : many}`;
  }
}
