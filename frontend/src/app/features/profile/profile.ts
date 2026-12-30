import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { AuthService } from '../../core/services/auth.service';
import { AdminService, RoleChangeRequest } from '../../core/services/admin.service';
import { ManagerPayoutService } from '../../core/services/manager-payout.service';
import { SubscriptionService } from '../../core/services/subscription.service';
import { FeedbackService } from '../../core/services/feedback.service';
import { ReportService } from '../../core/services/report.service';
import { User } from '../../shared/models/auth';
import { Report } from '../../shared/models/report';
import { SubscriptionStatus, TravelSubscription } from '../../shared/models/subscription';
import { Feedback } from '../../shared/models/feedback';
import { CurrentSubmission } from './current-submission';

@Component({
  imports: [CurrencyPipe, DatePipe, RouterLink, ReactiveFormsModule, CurrentSubmission],
  selector: 'app-profile',
  styleUrl: './profile.css',
  templateUrl: './profile.html',
})
export class Profile implements OnInit {
  private readonly authService = inject(AuthService);
  private readonly adminService = inject(AdminService);
  private readonly payoutService = inject(ManagerPayoutService);
  private readonly subscriptionService = inject(SubscriptionService);
  private readonly feedbackService = inject(FeedbackService);
  private readonly reportService = inject(ReportService);

  readonly user = signal<User | null>(null);
  readonly reports = signal<Report[]>([]);
  readonly reportsLoading = signal(true);
  readonly reportsError = signal('');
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
  readonly payoutLoading = signal(false);
  readonly payoutSaving = signal(false);
  readonly payoutError = signal('');
  readonly payoutMessage = signal('');

  readonly payoutForm = new FormGroup({
    paypalEmail: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.email, Validators.maxLength(127)],
    }),
  });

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
        if (user.role === 'TRAVEL_MANAGER' || user.role === 'ADMIN') this.loadPayoutProfile();
      },
      error: () => {
        this.userError.set('We could not load your profile. Please try again.');
        this.userLoading.set(false);
      },
    });

    this.loadSubscriptions();
    this.loadFeedback();
    this.loadReports();
  }

  loadReports(): void {
    this.reportsLoading.set(true);
    this.reportsError.set('');
    this.reportService.getMyReports().subscribe({
      next: (reports) => {
        this.reports.set([...reports].sort((a, b) => b.createdAt.localeCompare(a.createdAt)));
        this.reportsLoading.set(false);
      },
      error: () => {
        this.reportsError.set('We could not load your reports. Please try again.');
        this.reportsLoading.set(false);
      },
    });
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

  loadPayoutProfile(): void {
    this.payoutLoading.set(true);
    this.payoutError.set('');
    this.payoutService.getPaypalEmail().subscribe({
      next: (response) => {
        this.payoutForm.controls.paypalEmail.setValue(response.paypalEmail ?? '');
        this.payoutLoading.set(false);
      },
      error: () => {
        this.payoutError.set('We could not load your payout account. Please try again.');
        this.payoutLoading.set(false);
      },
    });
  }

  savePayoutProfile(): void {
    if (this.payoutSaving() || this.payoutForm.invalid) {
      this.payoutForm.markAllAsTouched();
      return;
    }

    this.payoutSaving.set(true);
    this.payoutError.set('');
    this.payoutMessage.set('');
    const paypalEmail = this.payoutForm.controls.paypalEmail.value.trim();
    this.payoutService.updatePaypalEmail(paypalEmail).subscribe({
      next: (response) => {
        this.payoutForm.controls.paypalEmail.setValue(response.paypalEmail ?? paypalEmail);
        this.payoutMessage.set('Your PayPal payout account has been saved.');
        this.payoutSaving.set(false);
      },
      error: (error) => {
        this.payoutError.set(error?.error?.message ?? 'We could not save your payout account. Please try again.');
        this.payoutSaving.set(false);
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
