import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { AuthService } from '../../core/services/auth.service';
import { AdminService, RoleChangeRequest } from '../../core/services/admin.service';
import { SubscriptionService } from '../../core/services/subscription.service';
import { FeedbackService } from '../../core/services/feedback.service';
import { User } from '../../shared/models/auth';
import { SubscriptionStatus, TravelSubscription } from '../../shared/models/subscription';
import { Feedback } from '../../shared/models/feedback';
import { CurrentSubmission } from './current-submission';

@Component({
  imports: [CurrencyPipe, DatePipe, RouterLink, CurrentSubmission],
  selector: 'app-profile',
  styleUrl: './profile.css',
  templateUrl: './profile.html',
})
export class Profile implements OnInit {
  private readonly authService = inject(AuthService);
  private readonly adminService = inject(AdminService);
  private readonly subscriptionService = inject(SubscriptionService);
  private readonly feedbackService = inject(FeedbackService);

  readonly user = signal<User | null>(null);
  readonly subscriptions = signal<TravelSubscription[]>([]);
  readonly feedback = signal<Feedback[]>([]);
  readonly userLoading = signal(true);
  readonly subscriptionsLoading = signal(true);
  readonly feedbackLoading = signal(true);
  readonly userError = signal('');
  readonly subscriptionsError = signal('');
  readonly feedbackError = signal('');
  readonly cancellingId = signal<string | null>(null);
  readonly cancelError = signal('');
  readonly roleRequest = signal<RoleChangeRequest | null>(null);
  readonly roleRequestLoading = signal(false);
  readonly roleRequestError = signal('');
  readonly roleRequestMessage = signal('');
  readonly roleRequestSubmitting = signal(false);

  readonly currentSubmission = computed(() =>
    this.subscriptions().find((item) =>
      item.status === 'PENDING_PAYMENT' || item.status === 'CONFIRMED',
    ) ?? null,
  );
  readonly displayName = computed(() => {
    const user = this.user();
    return user ? [user.username, user.lastName].filter(Boolean).join(' ') : '';
  });
  readonly roleLabel = computed(() => {
    switch (this.user()?.role) {
      case 'TRAVEL_MANAGER':
        return 'Traveler manager';
      case 'TRAVELER':
        return 'Traveler';
      case 'ADMIN':
        return 'Administrator';
      default:
        return this.user()?.role ?? 'User';
    }
  });

  ngOnInit(): void {
    this.loadProfile();
  }

  loadProfile(): void {
    this.userLoading.set(true);
    this.subscriptionsLoading.set(true);
    this.feedbackLoading.set(true);
    this.userError.set('');
    this.subscriptionsError.set('');
    this.feedbackError.set('');

    this.authService.getMe().subscribe({
      next: (user) => {
        this.user.set(user);
        this.userLoading.set(false);
        if (user.role === 'TRAVELER') this.loadRoleRequest();
      },
      error: () => {
        this.userError.set('We could not load your profile. Please try again.');
        this.userLoading.set(false);
      },
    });

    this.loadSubscriptions();
    this.loadFeedback();
  }

  loadRoleRequest(): void {
    this.roleRequestLoading.set(true);
    this.roleRequestError.set('');
    this.adminService.getMyRoleChangeRequest().subscribe({
      next: (request) => {
        this.roleRequest.set(request);
        this.roleRequestLoading.set(false);
      },
      error: () => {
        this.roleRequestError.set('We could not check your request status. Please try again.');
        this.roleRequestLoading.set(false);
      },
    });
  }

  submitRoleRequest(): void {
    if (this.roleRequestSubmitting()) return;
    this.roleRequestSubmitting.set(true);
    this.roleRequestMessage.set('');
    this.roleRequestError.set('');
    this.adminService.requestTravelManagerRole().subscribe({
      next: (request) => {
        this.roleRequest.set(request);
        this.roleRequestMessage.set('Your request has been sent to the admin.');
        this.roleRequestSubmitting.set(false);
      },
      error: (error) => {
        this.roleRequestError.set(error?.error?.message ?? 'Could not submit your request. Please try again.');
        this.roleRequestSubmitting.set(false);
      },
    });
  }

  loadSubscriptions(): void {
    this.subscriptionsLoading.set(true);
    this.subscriptionsError.set('');
    this.subscriptionService.listMine().subscribe({
      next: (subscriptions) => {
        this.subscriptions.set(
          [...subscriptions].sort((a, b) => b.createdAt.localeCompare(a.createdAt)),
        );
        this.subscriptionsLoading.set(false);
      },
      error: () => {
        this.subscriptionsError.set('We could not load your travel submissions. Please try again.');
        this.subscriptionsLoading.set(false);
      },
    });
  }

  loadFeedback(): void {
    this.feedbackLoading.set(true);
    this.feedbackError.set('');
    this.feedbackService.getMyFeedback().subscribe({
      next: (feedback) => {
        this.feedback.set(
          [...feedback].sort((a, b) => b.createdAt.localeCompare(a.createdAt)),
        );
        this.feedbackLoading.set(false);
      },
      error: () => {
        this.feedbackError.set('We could not load your feedback. Please try again.');
        this.feedbackLoading.set(false);
      },
    });
  }

  cancelSubmission(id: string): void {
    if (this.cancellingId()) return;

    this.cancellingId.set(id);
    this.cancelError.set('');
    this.subscriptionService.cancel(id).subscribe({
      next: (updated) => {
        this.subscriptions.update((items) =>
          items.map((item) => item.id === updated.id ? updated : item),
        );
        this.cancellingId.set(null);
      },
      error: () => {
        this.cancelError.set(
          'We could not cancel this submission. It may be too close to departure; please try again or contact support.',
        );
        this.cancellingId.set(null);
      },
    });
  }

  /** Travel title for a feedback entry, resolved from the user's subscriptions. */
  feedbackTravelTitle(fb: Feedback): string {
    const subscription = this.subscriptions().find((s) => s.id === fb.subscriptionId)
      ?? this.subscriptions().find((s) => s.travelId === fb.travelId);
    return subscription?.travelTitle || fb.travelId;
  }

  statusLabel(status: SubscriptionStatus): string {
    switch (status) {
      case 'PENDING_PAYMENT':
        return 'Awaiting payment';
      case 'CONFIRMED':
        return 'Confirmed';
      case 'CANCELLED':
        return 'Cancelled';
      case 'EXPIRED':
        return 'Expired';
    }
  }
}
