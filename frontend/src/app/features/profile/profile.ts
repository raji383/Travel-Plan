import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { AuthService } from '../../core/services/auth.service';
import { SubscriptionService } from '../../core/services/subscription.service';
import { User } from '../../shared/models/auth';
import { SubscriptionStatus, TravelSubscription } from '../../shared/models/subscription';
import { CurrentSubmission } from './current-submission';

@Component({
  imports: [CurrencyPipe, DatePipe, RouterLink, CurrentSubmission],
  selector: 'app-profile',
  styleUrl: './profile.css',
  templateUrl: './profile.html',
})
export class Profile implements OnInit {
  private readonly authService = inject(AuthService);
  private readonly subscriptionService = inject(SubscriptionService);

  readonly user = signal<User | null>(null);
  readonly subscriptions = signal<TravelSubscription[]>([]);
  readonly userLoading = signal(true);
  readonly subscriptionsLoading = signal(true);
  readonly userError = signal('');
  readonly subscriptionsError = signal('');
  readonly cancellingId = signal<string | null>(null);
  readonly cancelError = signal('');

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
    this.userError.set('');
    this.subscriptionsError.set('');

    this.authService.getMe().subscribe({
      next: (user) => {
        this.user.set(user);
        this.userLoading.set(false);
      },
      error: () => {
        this.userError.set('We could not load your profile. Please try again.');
        this.userLoading.set(false);
      },
    });

    this.loadSubscriptions();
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
